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
        meters < 1_000.0 -> t("%d m", meters.roundToInt())
        meters < 1_000_000.0 -> t("%.1f km", meters / 1_000.0)
        meters < 1_000_000_000.0 -> t("%.1f Mm", meters / 1_000_000.0)
        else -> t("%.2f Gm", meters / 1_000_000_000.0)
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
    "RETRACTED" -> t("RETRACTED")
    "DEPLOYED" -> t("EXTENDED")
    "DEPLOYING" -> t("DEPLOYING")
    "RETRACTING" -> t("RETRACTING")
    else -> EM_DASH
}

fun quantumStateLabel(raw: String?): String = when (raw) {
    "OFF" -> t("OFF") // Italian "SPENTO", English "OFF"
    "IDLE" -> t("READY")
    "ALIGNING" -> t("ALIGNMENT")
    "TRAVELING" -> t("TRAVELLING")
    "COOLDOWN" -> t("COOLING DOWN")
    else -> EM_DASH
}

fun operatorModeLabel(raw: String?): String = when (raw) {
    "FLIGHT" -> t("FLIGHT")
    "COMBAT" -> "COMBAT"
    "QUANTUM_NAVIGATION" -> "QUANTUM"
    "MINING" -> "MINING"
    "SALVAGE" -> "SALVAGE"
    "SCANNING" -> "SCAN"
    "REFUEL" -> "REFUEL"
    "TURRET" -> "TURRET"
    "MISSILE" -> "MISSILE"
    "INACTIVE" -> t("INACTIVE")
    else -> EM_DASH
}

fun doorOpenLabel(raw: String?): String = when (raw) {
    "OPENED" -> t("OPEN")
    "CLOSED" -> t("CLOSED")
    else -> EM_DASH
}

fun doorLockLabel(raw: String?): String = when (raw) {
    "LOCKED" -> t("LOCKED")
    "UNLOCKED" -> t("UNLOCKED")
    else -> EM_DASH
}

fun annunciatorLabel(state: String?): String = when (state) {
    "NOMINAL" -> "OK"
    "OFF" -> "OFF"
    "MINOR_FLASHING", "MINOR_ON" -> t("MINOR")
    "MAJOR_FLASHING", "MAJOR_ON" -> t("MAJOR")
    else -> EM_DASH
}

/** Top-bar context chip: what the player is doing right now. */
fun contextLabel(snapshot: Snapshot?): String {
    if (snapshot == null) return "OFFLINE"
    val game = snapshot.game
    if (game == null) return t("WAITING")
    if (game.menuOpen) return "MENU"
    if (game.state != "IN_GAME") return "MENU"
    val actor = snapshot.actor
    val ship = snapshot.ship
    return when {
        actor?.locomotion == "EVA" -> "EVA"
        actor?.locomotion == "ON_FOOT" -> t("ON FOOT")
        actor?.crewRole == "GUNNER" -> "GUNNER"
        actor?.operatorMode == "COMBAT" || actor?.operatorMode == "MISSILE" -> "COMBAT"
        actor?.crewRole == "CREW" -> t("CREW")
        ship?.flight?.landed == true -> t("LANDED")
        ship != null -> t("PILOT")
        else -> t("WAITING")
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
    // One decimal, using the user's locale separator (1.0 s in English, 1,0 s in Italian).
    return String.format(Locale.getDefault(), "%.1f s", s)
}

fun formatReminder(secs: Long): String = when {
    secs <= 0 -> t("off")
    secs % 60 == 0L -> t("%d min", secs / 60)
    else -> t("%d s", secs)
}

/** Title for the preview banner in the rule editor. */
fun ruleSampleTitle(rule: RuleConfig): String = when (rule.id) {
    "fuel.h2.low" -> t("H2 %d%%", percentInt(rule.warningThreshold ?: 0.25f))
    "fuel.qt.low" -> t("QT %d%%", percentInt(rule.warningThreshold ?: 0.20f))
    "shield.low" -> t("Shields %d%%", percentInt(rule.warningThreshold ?: 0.20f))
    "hull.low" -> t("Hull %d%%", percentInt(rule.warningThreshold ?: 0.35f))
    "pilot.oxygen.low" -> t("Oxygen %d%%", percentInt(rule.warningThreshold ?: 0.25f))
    "pilot.health.low" -> t("Health %d%%", percentInt(rule.warningThreshold ?: 0.30f))
    else -> rule.title.uppercase(Locale.getDefault())
}

fun contextTitle(id: String): String = when (id) {
    "inFlight" -> t("In flight")
    "landed" -> t("Landed")
    "onFoot" -> t("On foot")
    "combat" -> t("Combat")
    else -> id
}

fun familyTitle(id: String): String = when (id) {
    "fuel" -> t("Fuel")
    "shields" -> t("Shields")
    "hull" -> t("Hull")
    "threat" -> t("Threats")
    "systems" -> t("Systems")
    "pilot" -> t("Pilot")
    "combat" -> t("Combat")
    else -> id
}
