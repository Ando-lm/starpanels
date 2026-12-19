package gg.starpanels.app.data

import kotlinx.serialization.Serializable

@Serializable
data class ActionInfo(
    val name: String = "",
    val category: String = "",
    val holdable: Boolean = false,
)

@Serializable
data class NotifyConfig(
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val tts: Boolean = false,
    val repeatAudio: Boolean = false,
)

@Serializable
data class RuleConfig(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val family: String = "",
    val kind: String = "special",
    val enabled: Boolean = true,
    val severity: String = "warning",
    val warningThreshold: Float? = null,
    val criticalThreshold: Float? = null,
    val hysteresis: Float? = null,
    val valueUnit: String? = null,
    val enterDelayMs: Long = 0,
    val reminderSecs: Long = 0,
    val contexts: List<String> = emptyList(),
    val notify: NotifyConfig = NotifyConfig(),
) {
    val isThreshold: Boolean get() = kind == "threshold"
}

@Serializable
data class Catalog(
    val v: Int = 1,
    val actions: List<ActionInfo> = emptyList(),
    val rules: List<RuleConfig> = emptyList(),
)

@Serializable
data class LinkInfo(
    val demo: Boolean = false,
    val readOnly: Boolean = false,
    val gameConnected: Boolean = false,
    val stale: Boolean = true,
    val frameAgeMs: Long = 0,
    val lastError: String? = null,
)

@Serializable
data class GameInfo(
    val state: String? = null,
    val menuOpen: Boolean = false,
    val mode: String? = null,
)

@Serializable
data class AvailabilityInfo(val enabled: Boolean = false, val active: Boolean = false)

@Serializable
data class PowerInfo(
    val powerplants: Boolean = false,
    val engines: Boolean = false,
    val weapons: Boolean = false,
    val coolers: Boolean = false,
    val lifeSupport: Boolean = false,
    val gravityGenerators: Boolean = false,
    val sensors: Boolean = false,
    val shieldGenerators: Boolean = false,
    val shieldEmitters: Boolean = false,
) {
    val shieldsOn: Boolean get() = shieldGenerators && shieldEmitters
}

@Serializable
data class IfcsInfo(
    val coupled: AvailabilityInfo = AvailabilityInfo(),
    val esp: AvailabilityInfo = AvailabilityInfo(),
    val gravityCompensation: AvailabilityInfo = AvailabilityInfo(),
    val gSafe: AvailabilityInfo = AvailabilityInfo(),
    val cruiseMode: AvailabilityInfo = AvailabilityInfo(),
    val spacebrakeBoost: Boolean = false,
    val speedLimiter: AvailabilityInfo = AvailabilityInfo(),
    val proximityAssist: AvailabilityInfo = AvailabilityInfo(),
    val proximityAssistLanding: AvailabilityInfo = AvailabilityInfo(),
    val stability: AvailabilityInfo = AvailabilityInfo(),
    val core: AvailabilityInfo = AvailabilityInfo(),
    val windCompensation: AvailabilityInfo = AvailabilityInfo(),
    val commandBehaviour: AvailabilityInfo = AvailabilityInfo(),
    val gSafeDisabledByBoost: Boolean = false,
    val advancedHudScm: Boolean = false,
    val advancedHudNav: Boolean = false,
    val hudLabels: Boolean = false,
    val coursePrediction: Boolean = false,
)

@Serializable
data class InstrumentsInfo(
    val speedKmh: Float = 0f,
    val h2Fuel: Float = 0f,
    val qtFuel: Float? = null,
    val boostReserves: Float = 0f,
    val boostOutput: Float = 0f,
    val boostEngaged: Boolean = false,
    val boostCritical: Boolean = false,
    val gCurrent: Float? = null,
    val gMax: Float? = null,
    val altitudeM: Float? = null,
    val radarAltitudeM: Float = 0f,
    val verticalSpeedMs: Float = 0f,
    val atmoDensity: Float = 0f,
    val headingDeg: Float = 0f,
)

@Serializable
data class FlightInfo(
    val landed: Boolean? = null,
    val gear: String? = null,
    val vtol: String? = null,
    val transformation: String? = null,
    val ifcs: IfcsInfo? = null,
    val instruments: InstrumentsInfo? = null,
    val lightAmplification: Boolean? = null,
)

@Serializable
data class ShieldsInfo(
    val level: Float = 0f,
    val faces: List<Float> = emptyList(),
)

@Serializable
data class MasterModeInfo(val mode: String? = null, val spooled: Boolean = false)

@Serializable
data class QuantumInfo(
    val state: String? = null,
    val spool: Float = 0f,
    val calibration: Float = 0f,
    val destination: String? = null,
    val etaSeconds: Float? = null,
    val remainingDistanceM: Double? = null,
)

@Serializable
data class DoorsInfo(val open: String? = null, val lock: String? = null)

@Serializable
data class AnnunciatorsInfo(
    val pwr: String? = null,
    val wpn: String? = null,
    val thr: String? = null,
    val shld: String? = null,
    val cool: String? = null,
    val qdrv: String? = null,
    val radr: String? = null,
    val prox: String? = null,
    val hit: String? = null,
    val misl: String? = null,
)

@Serializable
data class ShipInfo(
    val name: String? = null,
    val className: String? = null,
    val manufacturer: String? = null,
    val vehicleType: String? = null,
    val lightsEnabled: Boolean = false,
    val doors: DoorsInfo? = null,
    val annunciators: AnnunciatorsInfo? = null,
    val flight: FlightInfo? = null,
    val power: PowerInfo? = null,
    val shields: ShieldsInfo? = null,
    val health: Float? = null,
    val masterMode: MasterModeInfo? = null,
    val quantumTravel: QuantumInfo? = null,
)

@Serializable
data class WeaponsSettingsInfo(
    val fallbackConvergenceDistance: Boolean = false,
    val magnifiedUi: Boolean = false,
    val precisionLines: Boolean = false,
    val staggeredFire: Boolean = false,
    val useLagPips: Boolean = false,
    val useSinglePips: Boolean = false,
    val useFadingPips: Boolean = false,
    val gimbalsLocked: Boolean = false,
)

@Serializable
data class WeaponItemInfo(
    val name: String = "",
    val isPowered: Boolean = false,
    val readyToFire: Boolean = false,
    val containedInPreset: Boolean = false,
)

@Serializable
data class WeaponsInfo(
    val presetIndex: Int = 0,
    val presetName: String = "",
    val settings: WeaponsSettingsInfo = WeaponsSettingsInfo(),
    val items: List<WeaponItemInfo> = emptyList(),
    val decoy: Int? = null,
    val noise: Int? = null,
)

@Serializable
data class VitalsInfo(
    val health: Float? = null,
    val oxygen: Float? = null,
    val hunger: Float? = null,
    val thirst: Float? = null,
    val bodyTempC: Float? = null,
    val heartRate: Float? = null,
    val gravityG: Float? = null,
    val pressureAtm: Float? = null,
    val intoxicationLevel: Int? = null,
)

@Serializable
data class ActorInfo(
    val playerName: String? = null,
    val locomotion: String? = null,
    val crewRole: String? = null,
    val seatName: String? = null,
    val operatorMode: String? = null,
    val location: String? = null,
    val locationSystem: String? = null,
    val jurisdiction: String? = null,
    val armisticeZone: Boolean = false,
    val crimeStat: Int = 0,
    val vitals: VitalsInfo? = null,
)

@Serializable
data class DebugInfo(
    val fps: Float? = null,
    val frameTimeMs: Float? = null,
    val mainThreadMs: Float? = null,
    val renderThreadMs: Float? = null,
    val gpuMs: Float? = null,
    val vramUsedMb: Int? = null,
    val vramBudgetMb: Int? = null,
    val pingMs: Float? = null,
    val packetLossPercent: Float? = null,
    val serverFps: Float? = null,
)

@Serializable
data class Alert(
    val id: String = "",
    val ruleId: String = "",
    val title: String = "",
    val detail: String = "",
    val severity: String = "warning",
    val status: String = "active",
    val createdAtMs: Long = 0,
    val resolvedAtMs: Long? = null,
    val ackAtMs: Long? = null,
    val snoozedUntilMs: Long? = null,
    val notifySeq: Long = 0,
    val notify: NotifyConfig = NotifyConfig(sound = false, vibration = false, tts = false, repeatAudio = false),
    val ttsText: String = "",
    val system: Boolean = false,
)

@Serializable
data class AlertsInfo(
    val active: List<Alert> = emptyList(),
    val history: List<Alert> = emptyList(),
)

@Serializable
data class Snapshot(
    val v: Int = 1,
    val seq: Long = 0,
    val tsMs: Long = 0,
    val frameSeq: Long? = null,
    val link: LinkInfo = LinkInfo(),
    val game: GameInfo? = null,
    val ship: ShipInfo? = null,
    val actor: ActorInfo? = null,
    val weapons: WeaponsInfo? = null,
    val debug: DebugInfo? = null,
    val alerts: AlertsInfo = AlertsInfo(),
)
