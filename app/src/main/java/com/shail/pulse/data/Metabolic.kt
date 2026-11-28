package com.shail.pulse.data

import java.time.LocalDate
import java.util.Locale
import kotlin.math.ln

enum class MarkerLevel(val label: String) { OPTIMAL("Optimal"), NORMAL("Normal"), BORDERLINE("Borderline"), HIGH("High") }

enum class MarkerKind(val label: String, val insulinResistance: Boolean) {
    HOMA_IR("HOMA-IR", true), TYG("TyG index", true), TG_HDL("TG / HDL", true),
    FASTING_GLUCOSE("Fasting glucose", false), A1C("HbA1c", false),
}

/** One metabolic marker with the value shown, its level and the reference range it was judged on. */
data class MetabolicMarker(
    val kind: MarkerKind,
    val value: Double,
    val display: String,
    val unit: String,
    val level: MarkerLevel,
    val range: String,
    val source: String,
) {
    val name get() = kind.label
}

data class MetabolicSummary(
    /** Plain-language read: insulin sensitivity, or blood sugar when that's the bigger concern. */
    val headline: String,
    val level: MarkerLevel,
    val primary: MetabolicMarker,
    val markers: List<MetabolicMarker>,
    /** Which lab values would add a missing insulin resistance marker. */
    val missing: List<String>,
    /** Where the numbers came from, for the card's corner label. */
    val sourceLabel: String,
)

/** mg/dL per mmol/L for each analyte. */
object LabUnits {
    const val GLUCOSE = 18.016
    const val TRIGLYCERIDES = 88.57
    const val CHOLESTEROL = 38.67
}

/**
 * Insulin resistance can't be measured by a wearable, so Pulse works it out from blood tests the
 * user enters (plus fasting glucose from Health Connect when they log it there):
 *
 *  - HOMA-IR = fasting glucose (mg/dL) x fasting insulin (µIU/mL) / 405 (Matthews 1985).
 *    Under 1.0 optimal, up to 1.9 normal, 1.9-2.9 early insulin resistance, above 2.9 significant.
 *  - TyG index = ln(triglycerides x glucose / 2), both fasting mg/dL (Simental-Mendía 2008).
 *    Above about 8.5 suggests insulin resistance; 8.8+ is a stronger signal.
 *  - Triglyceride / HDL ratio (mg/dL). Under 2 is ideal, above 3 suggests insulin resistance.
 *  - Fasting glucose and HbA1c, against the ADA prediabetes and diabetes cut-offs.
 *
 * This is a wellness read, not a diagnosis.
 */
object Metabolic {

    data class Glucose(val mgdl: Double, val fromLab: Boolean, val source: String)

    /** Fasting glucose: the lab value, or the 30-day average of fasting readings logged in Health Connect. */
    fun fastingGlucose(h: History, p: Profile, date: LocalDate = h.last): Glucose? {
        p.fastingGlucose?.takeIf { p.labsApplyOn(date) }?.let { return Glucose(it.toDouble(), true, "Lab result") }
        val logged = (0L..29L).mapNotNull { h.value(Metric.FASTING_GLUCOSE, date.minusDays(it)) }
        return logged.takeIf { it.isNotEmpty() }?.average()
            ?.let { Glucose(it, false, "Health Connect, ${logged.size}-reading average") }
    }

    fun summary(h: History, p: Profile, date: LocalDate = h.last, mmol: Boolean = false): MetabolicSummary? {
        val labs = p.labsApplyOn(date)
        val glucose = fastingGlucose(h, p, date)
        val insulin = p.fastingInsulin?.takeIf { labs }
        val tg = p.triglycerides?.takeIf { labs }
        val hdl = p.hdl?.takeIf { labs }
        val a1c = p.a1c?.takeIf { labs }
        val glucoseNote = if (glucose?.fromLab == false) " (glucose from Health Connect)" else ""
        val out = mutableListOf<MetabolicMarker>()

        if (glucose != null && insulin != null) {
            val homa = glucose.mgdl * insulin / 405
            out += MetabolicMarker(
                MarkerKind.HOMA_IR, homa, homa.fmt(1), "", when {
                    homa < 1.0 -> MarkerLevel.OPTIMAL
                    homa < 1.9 -> MarkerLevel.NORMAL
                    homa <= 2.9 -> MarkerLevel.BORDERLINE
                    else -> MarkerLevel.HIGH
                }, "Under 1.0 optimal · over 2.9 high", "Fasting glucose × insulin$glucoseNote",
            )
        }
        if (glucose != null && tg != null) {
            val tyg = ln(tg * glucose.mgdl / 2)
            out += MetabolicMarker(
                MarkerKind.TYG, tyg, tyg.fmt(2), "", when {
                    tyg < 8.0 -> MarkerLevel.OPTIMAL
                    tyg < 8.5 -> MarkerLevel.NORMAL
                    tyg < 8.8 -> MarkerLevel.BORDERLINE
                    else -> MarkerLevel.HIGH
                }, "Under 8.5 normal · 8.8+ high", "Triglycerides × glucose$glucoseNote",
            )
        }
        if (tg != null && hdl != null && hdl > 0) {
            // The ratio's cut-offs are for mg/dL; it's shown that way in both unit systems.
            val ratio = tg.toDouble() / hdl
            out += MetabolicMarker(
                MarkerKind.TG_HDL, ratio, ratio.fmt(1), "", when {
                    ratio < 1.0 -> MarkerLevel.OPTIMAL
                    ratio < 2.0 -> MarkerLevel.NORMAL
                    ratio <= 3.0 -> MarkerLevel.BORDERLINE
                    else -> MarkerLevel.HIGH
                }, "Under 2 ideal · over 3 high (mg/dL)", "Triglycerides ÷ HDL",
            )
        }
        if (glucose != null) {
            val g = glucose.mgdl
            out += MetabolicMarker(
                MarkerKind.FASTING_GLUCOSE, g,
                if (mmol) (g / LabUnits.GLUCOSE).fmt(1) else g.fmt(0),
                if (mmol) "mmol/L" else "mg/dL",
                when {
                    g < 90 -> MarkerLevel.OPTIMAL
                    g < 100 -> MarkerLevel.NORMAL
                    g < 126 -> MarkerLevel.BORDERLINE
                    else -> MarkerLevel.HIGH
                },
                if (mmol) "Under 5.6 normal · 7.0+ high" else "Under 100 normal · 126+ high", glucose.source,
            )
        }
        if (a1c != null) {
            out += MetabolicMarker(
                MarkerKind.A1C, a1c, a1c.fmt(1), "%", when {
                    a1c < 5.4 -> MarkerLevel.OPTIMAL
                    a1c < 5.7 -> MarkerLevel.NORMAL
                    a1c < 6.5 -> MarkerLevel.BORDERLINE
                    else -> MarkerLevel.HIGH
                }, "Under 5.7 normal · 6.5+ high", "Lab result",
            )
        }
        if (out.isEmpty()) return null

        // HOMA-IR is the most direct measure, then TyG, then the lipid ratio.
        val ir = out.filter { it.kind.insulinResistance }
        val sugar = out.filter { !it.kind.insulinResistance }.maxByOrNull { it.level.ordinal }
        val irLevel = ir.firstOrNull()?.level
        // Blood sugar in the prediabetes or diabetes range outweighs a reassuring insulin marker.
        val sugarFirst = sugar != null && sugar.level >= MarkerLevel.BORDERLINE && (irLevel == null || sugar.level > irLevel)
        val primary = if (sugarFirst || ir.isEmpty()) sugar!! else ir.first()
        val level = primary.level
        val headline = when {
            sugarFirst && level == MarkerLevel.HIGH -> "Blood sugar in the diabetes range"
            sugarFirst -> "Blood sugar in the prediabetes range"
            ir.isEmpty() -> "Add labs for insulin resistance"
            else -> when (level) {
                MarkerLevel.OPTIMAL -> "Very insulin sensitive"
                MarkerLevel.NORMAL -> "Insulin sensitive"
                MarkerLevel.BORDERLINE -> "Early insulin resistance"
                MarkerLevel.HIGH -> "Likely insulin resistant"
            }
        }
        val missing = buildList {
            if (glucose == null) add("fasting glucose")
            if (insulin == null) add("fasting insulin")
            if (tg == null) add("triglycerides")
            if (hdl == null) add("HDL")
        }
        val anyLab = insulin != null || tg != null || hdl != null || a1c != null || glucose?.fromLab == true
        val anyHc = glucose?.fromLab == false
        val sourceLabel = when {
            anyLab && anyHc -> "LABS + HEALTH CONNECT"
            anyHc -> "FROM HEALTH CONNECT"
            else -> "FROM LABS"
        }
        return MetabolicSummary(headline, level, primary, out, missing, sourceLabel)
    }

    /** One band of a marker's gauge, in the marker's own units (mg/dL for glucose). */
    data class ZoneBand(val from: Double, val to: Double, val level: MarkerLevel)

    /** The cut-offs each marker is judged on, as gauge bands. Mirrors the levels in [summary]. */
    fun zones(kind: MarkerKind): List<ZoneBand> {
        fun z(vararg cuts: Double) = listOf(MarkerLevel.OPTIMAL, MarkerLevel.NORMAL, MarkerLevel.BORDERLINE, MarkerLevel.HIGH)
            .mapIndexed { i, l -> ZoneBand(cuts[i], cuts[i + 1], l) }
        return when (kind) {
            MarkerKind.HOMA_IR -> z(0.0, 1.0, 1.9, 2.9, 4.5)
            MarkerKind.TYG -> z(7.0, 8.0, 8.5, 8.8, 9.6)
            MarkerKind.TG_HDL -> z(0.0, 1.0, 2.0, 3.0, 5.0)
            MarkerKind.FASTING_GLUCOSE -> z(65.0, 90.0, 100.0, 126.0, 150.0)
            MarkerKind.A1C -> z(4.5, 5.4, 5.7, 6.5, 7.5)
        }
    }

    /** "0.2 from borderline" style note: how far a marker is from the next, worse zone. */
    fun headroom(m: MetabolicMarker): String? {
        val bands = zones(m.kind)
        val i = bands.indexOfFirst { m.value < it.to }.let { if (it < 0) bands.lastIndex else it }
        val next = bands.getOrNull(i + 1) ?: return "In the highest band"
        val gap = next.from - m.value
        val unitFactor = if (m.kind == MarkerKind.FASTING_GLUCOSE && m.unit == "mmol/L") LabUnits.GLUCOSE else 1.0
        val shown = gap / unitFactor
        val d = when (m.kind) { MarkerKind.TYG -> 2; MarkerKind.FASTING_GLUCOSE -> if (unitFactor > 1) 1 else 0; else -> 1 }
        val unit = when (m.kind) { MarkerKind.FASTING_GLUCOSE -> " ${m.unit}"; MarkerKind.A1C -> "%"; else -> "" }
        return "${shown.fmt(d)}$unit from ${next.level.label.lowercase()}"
    }

    private fun Double.fmt(d: Int) = String.format(Locale.getDefault(), "%.${d}f", this)
}
