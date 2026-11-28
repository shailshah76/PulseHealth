package com.shail.pulse.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shail.pulse.data.Goals
import com.shail.pulse.data.History
import com.shail.pulse.data.Profile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ChatMessage(val id: Long, val fromUser: Boolean, val text: String, val streaming: Boolean = false)

data class Brief(val text: String = "", val streaming: Boolean = false)

class CoachViewModel : ViewModel() {

    private val engine = CoachEngine()
    val status: StateFlow<ModelStatus> = engine.status

    private val _brief = MutableStateFlow(Brief())
    val brief: StateFlow<Brief> = _brief.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    /** True while a chat reply is being written. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    // Gemini Nano serves one request at a time.
    private val gate = Mutex()
    private var snapshot: CoachSnapshot? = null
    private var briefKey: String? = null
    private var briefJob: Job? = null
    private var chatJob: Job? = null
    private var nextId = 0L

    init {
        viewModelScope.launch { engine.prepare() }
    }

    fun retryModel() {
        viewModelScope.launch {
            engine.prepare()
            briefKey = null
            snapshot?.let { generateBrief(it) }
        }
    }

    /** Feed in the latest data; regenerates the daily brief when the numbers that matter change. */
    fun update(h: History, goals: Goals, profile: Profile = Profile()) {
        // A few map lookups; cheap enough to do inline so a question asked right away has data.
        val s = CoachSnapshot.from(h, goals, profile = profile)
        snapshot = s
        if (s.briefKey != briefKey) generateBrief(s)
    }

    private fun generateBrief(s: CoachSnapshot) {
        briefKey = s.briefKey
        briefJob?.cancel()
        briefJob = viewModelScope.launch {
            _brief.value = Brief("", streaming = true)
            var text = ""
            reply(s, BRIEF_PROMPT, maxTokens = 160, fallback = { RuleCoach.brief(s) }).collect { delta ->
                text += delta
                _brief.value = Brief(text.trimStart(), streaming = true)
            }
            _brief.value = Brief(text.trim(), streaming = false)
        }
    }

    fun ask(question: String) {
        val q = question.trim()
        val s = snapshot
        if (q.isEmpty() || s == null || _busy.value) return
        val history = _messages.value.takeLast(6)
        val replyId = nextId + 1
        _messages.update { it + ChatMessage(nextId, true, q) + ChatMessage(replyId, false, "", streaming = true) }
        nextId += 2
        _busy.value = true
        chatJob = viewModelScope.launch {
            var text = ""
            try {
                reply(s, chatPrompt(history, q), maxTokens = 320, fallback = { RuleCoach.answer(q, s) }).collect { delta ->
                    text += delta
                    setReply(replyId, text.trimStart(), streaming = true)
                }
                setReply(replyId, text.trim().ifEmpty { RuleCoach.answer(q, s) }, streaming = false)
            } finally {
                _busy.value = false
                _messages.update { list -> list.map { if (it.id == replyId && it.streaming) it.copy(streaming = false) else it } }
            }
        }
    }

    fun stop() {
        chatJob?.cancel()
    }

    fun clearChat() {
        chatJob?.cancel()
        _messages.value = emptyList()
    }

    private fun setReply(id: Long, text: String, streaming: Boolean) {
        _messages.update { list -> list.map { if (it.id == id) it.copy(text = text, streaming = streaming) else it } }
    }

    /**
     * Streams an answer from Gemini Nano, or types out the rule-based answer when the model isn't
     * usable, so both paths look the same in the UI.
     */
    private fun reply(s: CoachSnapshot, prompt: String, maxTokens: Int, fallback: () -> String): Flow<String> = flow {
        // Don't answer from the fallback while the model is still being checked or downloaded.
        val st = engine.status.first { it is ModelStatus.Ready || it is ModelStatus.Unavailable }
        gate.withLock {
            if (st is ModelStatus.Ready) {
                var any = false
                val ok = runCatching {
                    engine.stream(SYSTEM, "MY DATA\n${s.toPrompt()}\n\n$prompt", maxTokens).collect { any = true; emit(it) }
                }
                ok.exceptionOrNull()?.let { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    android.util.Log.w("Pulse", "Coach generation failed", e)
                }
                if (any && ok.isSuccess) return@withLock
            }
            for (word in fallback().split(" ")) {
                emit("$word ")
                delay(18)
            }
        }
    }

    private fun chatPrompt(history: List<ChatMessage>, q: String) = buildString {
        if (history.isNotEmpty()) {
            appendLine("CONVERSATION SO FAR")
            history.forEach { appendLine((if (it.fromUser) "User: " else "Coach: ") + it.text.take(400)) }
            appendLine()
        }
        append("User: $q\nCoach:")
    }

    override fun onCleared() {
        engine.close()
    }

    private companion object {
        const val SYSTEM = "You are Pulse Coach, an expert, encouraging performance and recovery coach inside a " +
            "fitness tracker app. You are given the user's latest wearable data under MY DATA. " +
            "Ground every answer in that data and quote specific numbers. Be concise: at most 4 short sentences, " +
            "or up to 4 bullet lines starting with \"• \". Always end with one clear, practical action. " +
            "Use plain text with no markdown, headings or asterisks. Never invent numbers that are not in the data. " +
            "You are not a doctor: do not diagnose; if something looks concerning (such as resting heart rate far " +
            "above usual for several days), suggest checking with a healthcare professional."

        const val BRIEF_PROMPT = "Write my brief for today in under 60 words: one sentence on how recovered I am " +
            "and the main reason, one specific recommendation for today's training using my strain target, and one " +
            "for tonight's sleep."
    }
}
