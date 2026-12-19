package gg.starpanels.app.ui

import gg.starpanels.app.data.RuleConfig
import gg.starpanels.app.data.Snapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

const val EM_DASH = "—"

fun ratioPercent(value: Float?): String {
    if (value == null || !value.isFinite()) return EM_DASH
    return "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%"
}

fun percentInt(ratio: Float): Int = (ratio.coerceIn(0f, 1f) * 100f).roundToInt()

fun fixed(value: Float?, decimals: Int = 1, fallback: String = EM_DASH): String {
    if (value == null || !value.isFinite()) return fallback
    return String.format(Locale.US, "%.${decimals}f", value)
}

fun signed(value: Float?, decimals: Int = 1, fallback: String = EM_DASH): String {
    if (value == null || !value.isFinite()) return fallback
    val text = String.format(Locale.US, "%.${decimals}f", value)
    return if (value > 0f) "+$text" else text
}

/** Altitude is shown in metres below 1 km and in km above, using the same dot decimal as the mockups. */
fun altitude(meters: Float?): String {
    if (meters == null || !meters.isFinite() || meters >= 999_000f) return EM_DASH
    return if (abs(meters) >= 1_000f) {
        String.format(Locale.US, "%.1f", meters / 1_000f)
    } else {
        meters.roundToInt().toString()
    }
}

fun altitudeUnit(meters: Float?): String {
    if (meters == null || !meters.isFinite() || meters >= 999_000f) return ""
    return if (abs(meters) >= 1_000f) "km" else "m"
}

fun eta(seconds: Float?): String {
    if (seconds == null || !seconds.isFinite() || seconds < 0f) return EM_DASH
    val total = seconds.roundToInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

fun distance(meters: Double?): String {
    if (meters == null || !meters.isFinite() || meters < 0.0) return EM_DASH
    return when {
        meters < 1_000.0 -> "${meters.roundToInt()} m"
        meters < 1_000_000.0 -> String.format(Locale.US, "%.1f km", meters / 1_000.0)
        meters < 1_000_000_000.0 -> String.format(Locale.US, "%.1f Mm", meters / 1_000_000.0)
        else -> String.format(Locale.US, "%.2f Gm", meters / 1_000_000_000.0)
    }
}

fun percentRatio(value: Float): Float = value.coerceIn(0f, 1f)

fun masterModeLabel(raw: String?): String = when (raw) {
    "NAVIGATION" -> "NAV"
    "SCM" -> "SCM"
    "STEALTH" -> "STLTH"
    else -> EM_DASH
}

fun gearLabel(raw: String?): String = when (raw) {
    "RETRACTED" -> "RITRATTO"
    "DEPLOYED" -> "ESTESO"
    "DEPLOYING" -> "IN USCITA"
    "RETRACTING" -> "IN RIENTRO"
    else -> EM_DASH
}

fun quantumStateLabel(raw: String?): String = when (raw) {
    "OFF" -> "SPENTO"
    "IDLE" -> "PRONTO"
    "ALIGNING" -> "ALLINEAMENTO"
    "TRAVELING" -> "IN VIAGGIO"
    "COOLDOWN" -> "RAFFREDDAMENTO"
    else -> EM_DASH
}

fun operatorModeLabel(raw: String?): String = when (raw) {
    "FLIGHT" -> "VOLO"
    "COMBAT" -> "COMBAT"
    "QUANTUM_NAVIGATION" -> "QUANTUM"
    "MINING" -> "MINING"
    "SALVAGE" -> "SALVAGE"
    "SCANNING" -> "SCAN"
    "REFUEL" -> "REFUEL"
    "TURRET" -> "TURRET"
    "MISSILE" -> "MISSILE"
    "INACTIVE" -> "INATTIVA"
    else -> "—"
}

fun doorOpenLabel(raw: String?): String = when (raw) {
    "OPENED" -> "APERTE"
    "CLOSED" -> "CHIUSE"
    else -> EM_DASH
}

fun doorLockLabel(raw: String?): String = when (raw) {
    "LOCKED" -> "BLOCCATE"
    "UNLOCKED" -> "SBLOCCATE"
    else -> EM_DASH
}

fun annunciatorLabel(state: String?): String = when (state) {
    "NOMINAL" -> "OK"
    "OFF" -> "OFF"
    "MINOR_FLASHING", "MINOR_ON" -> "MINORE"
    "MAJOR_FLASHING", "MAJOR_ON" -> "GRAVE"
    else -> EM_DASH
}

/** Top-bar context chip: what the player is doing right now. */
fun contextLabel(snapshot: Snapshot?): String {
    if (snapshot == null) return "OFFLINE"
    val game = snapshot.game
    if (game == null) return "IN ATTESA"
    if (game.menuOpen) return "MENU"
    if (game.state != "IN_GAME") return "MENU"
    val actor = snapshot.actor
    val ship = snapshot.ship
    return when {
        actor?.locomotion == "EVA" -> "EVA"
        actor?.locomotion == "ON_FOOT" -> "A PIEDI"
        actor?.crewRole == "GUNNER" -> "GUNNER"
        actor?.operatorMode == "COMBAT" || actor?.operatorMode == "MISSILE" -> "COMBAT"
        actor?.crewRole == "CREW" -> "EQUIPAGGIO"
        ship?.flight?.landed == true -> "A TERRA"
        ship != null -> "PILOTA"
        else -> "IN ATTESA"
    }
}

fun timeHm(tsMs: Long): String {
    val ts = if (tsMs > 0) tsMs else System.currentTimeMillis()
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
}

fun timeHms(tsMs: Long): String {
    val ts = if (tsMs > 0) tsMs else System.currentTimeMillis()
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
}

fun formatDelayMs(ms: Long): String {
    val s = ms / 1000f
    return String.format(Locale.US, "%.1f", s).replace('.', ',') + " s"
}

fun formatReminder(secs: Long): String = when {
    secs <= 0 -> "off"
    secs % 60 == 0L -> "${secs / 60} min"
    else -> "${secs} s"
}

/** Title for the preview banner in the rule editor. */
fun ruleSampleTitle(rule: RuleConfig): String = when (rule.id) {
    "fuel.h2.low" -> "H2 ${percentInt(rule.warningThreshold ?: 0.25f)}%"
    "fuel.qt.low" -> "QT ${percentInt(rule.warningThreshold ?: 0.20f)}%"
    "shield.low" -> "Scudi ${percentInt(rule.warningThreshold ?: 0.20f)}%"
    "hull.low" -> "Scafo ${percentInt(rule.warningThreshold ?: 0.35f)}%"
    "pilot.oxygen.low" -> "Ossigeno ${percentInt(rule.warningThreshold ?: 0.25f)}%"
    "pilot.health.low" -> "Salute ${percentInt(rule.warningThreshold ?: 0.30f)}%"
    else -> rule.title.uppercase(Locale.ITALIAN)
}

fun contextTitle(id: String): String = when (id) {
    "inFlight" -> "In volo"
    "landed" -> "A terra"
    "onFoot" -> "A piedi"
    "combat" -> "Combat"
    else -> id
}

fun familyTitle(id: String): String = when (id) {
    "fuel" -> "Carburante"
    "shields" -> "Scudi"
    "hull" -> "Scafo"
    "threat" -> "Minacce"
    "systems" -> "Sistemi"
    "pilot" -> "Pilota"
    "combat" -> "Combattimento"
    else -> id
}
