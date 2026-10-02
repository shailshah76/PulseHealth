package com.shail.pulse.coach

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull

sealed interface ModelStatus {
    data object Checking : ModelStatus
    /** [progress] is 0..1, or null while the size is still unknown. */
    data class Downloading(val progress: Float?) : ModelStatus
    data object Ready : ModelStatus
    /** Gemini Nano isn't on this phone (or AICore failed), so the rule-based coach answers instead. */
    data class Unavailable(val reason: String) : ModelStatus
}

/**
 * Thin wrapper around Gemini Nano through the ML Kit GenAI Prompt API. Everything runs on device
 * via AICore; no health data leaves the phone.
 */
class CoachEngine {
    private var model: GenerativeModel? = null
    private var systemPromptSupported = false

    private val _status = MutableStateFlow<ModelStatus>(ModelStatus.Checking)
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    suspend fun prepare() {
        _status.value = ModelStatus.Checking
        val m = runCatching { Generation.getClient() }.getOrElse {
            _status.value = ModelStatus.Unavailable("On-device AI isn't supported on this phone")
            return
        }
        model = m
        try {
            val initial = m.checkStatus()
            android.util.Log.i("Pulse", "Gemini Nano status: $initial")
            when (initial) {
                FeatureStatus.UNAVAILABLE -> {
                    _status.value = ModelStatus.Unavailable("Gemini Nano isn't available on this phone")
                    return
                }
                FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> download(m)
            }
            if (_status.value is ModelStatus.Unavailable) return
            systemPromptSupported = runCatching { m.isSystemPromptAvailable() }.getOrDefault(false)
            m.warmup()
            _status.value = ModelStatus.Ready
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("Pulse", "Gemini Nano unavailable", e)
            _status.value = ModelStatus.Unavailable("On-device AI couldn't start (${e.message ?: "AICore error"})")
        }
    }

    /**
     * Waits for AICore to finish fetching the model. The download flow doesn't always complete on its
     * own (for example when AICore was already downloading for another app), so we stop on the first
     * "completed" signal and also poll [GenerativeModel.checkStatus] as a backstop.
     */
    private suspend fun download(m: GenerativeModel) {
        var total = 0L
        _status.value = ModelStatus.Downloading(null)
        val poll = flow {
            while (true) {
                delay(4_000)
                if (m.checkStatus() == FeatureStatus.AVAILABLE) emit(DownloadStatus.DownloadCompleted)
            }
        }
        val end = merge(m.download(), poll).first { s ->
            android.util.Log.i("Pulse", "Gemini Nano download: $s")
            when (s) {
                is DownloadStatus.DownloadStarted -> total = s.bytesToDownload
                is DownloadStatus.DownloadProgress -> _status.value = ModelStatus.Downloading(
                    if (total > 0) (s.totalBytesDownloaded.toFloat() / total).coerceIn(0f, 1f) else null
                )
                else -> Unit
            }
            s is DownloadStatus.DownloadCompleted || s is DownloadStatus.DownloadFailed
        }
        if (end is DownloadStatus.DownloadFailed) {
            android.util.Log.w("Pulse", "Gemini Nano download failed", end.e)
            _status.value = ModelStatus.Unavailable("Model download failed. Check Wi-Fi and storage, then retry.")
        }
    }

    /** Streams the reply as text deltas. */
    fun stream(system: String, prompt: String, maxTokens: Int = 256): Flow<String> {
        val m = model ?: return flow { }
        val request = if (systemPromptSupported) {
            generateContentRequest(SystemInstruction(system), TextPart(prompt)) { tune(maxTokens) }
        } else {
            generateContentRequest(TextPart("$system\n\n$prompt")) { tune(maxTokens) }
        }
        return m.generateContentStream(request).mapNotNull { it.candidates.firstOrNull()?.text }
    }

    private fun com.google.mlkit.genai.prompt.GenerateContentRequest.Builder.tune(maxTokens: Int) {
        temperature = 0.4f
        topK = 16
        maxOutputTokens = maxTokens
    }

    fun close() {
        runCatching { model?.close() }
    }
}
