package gg.starpanels.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.data.Alert
import gg.starpanels.app.data.RuleConfig
import gg.starpanels.app.data.ShipInfo
import gg.starpanels.app.data.UiState
import gg.starpanels.app.data.WeaponsInfo
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.EM_DASH
import gg.starpanels.app.ui.annunciatorLabel
import gg.starpanels.app.ui.components.AvButton
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.BtnTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.LinearBar
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.components.SegmentGauge
import gg.starpanels.app.ui.components.StarSwitch
import gg.starpanels.app.ui.components.color
import gg.starpanels.app.ui.components.soft
import gg.starpanels.app.ui.masterModeLabel
import gg.starpanels.app.ui.operatorModeLabel
import gg.starpanels.app.ui.ratioPercent
import gg.starpanels.app.ui.t
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import java.util.Locale
import kotlin.math.roundToInt

private const val MFD_POWER = "power"
private const val MFD_SHIELDS = "shields"
private const val MFD_WEAPONS = "weapons"
private const val MFD_DAMAGE = "damage"

private fun mfdRule(state: UiState, id: String): RuleConfig? = state.catalog.rules.firstOrNull { it.id == id }

private fun mfdThreshold(value: Float?, rule: RuleConfig?): AvTone {
    if (value == null) return AvTone.NEUTRAL
    val crit = rule?.criticalThreshold ?: 0.10f
    val warn = rule?.warningThreshold ?: 0.20f
    return when {
        value <= crit -> AvTone.CRIT
        value <= warn -> AvTone.WARN
        else -> AvTone.OK
    }
}

/**
 * MFD Deck: four original avionics-style panels built only from official telemetry and allowlisted
 * actions. It intentionally does not show power pips or repair buttons: those are not in the API.
 * The deck renders even without a ship (dashes and disabled controls) so its layout can be explored
 * on foot or in demo mode. Any panel can be expanded to the full deck area.
 */
@Composable
fun MfdScreen(state: UiState, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val snap = state.snapshot
    val ship = snap?.ship
    val ctx = ActionContext(state)
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(t("MFD DECK"), style = AvType.cardTitle.copy(fontSize = 28.sp, lineHeight = 27.sp, letterSpacing = 1.4.sp))
                Spacer(Modifier.width(11.dp))
                Text(
                    t("Original StarPanels MFDs · data from the ship telemetry · ON/OFF power groups only"),
                    style = AvType.body.copy(fontSize = 10.sp, color = Av.Muted),
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (ship == null) {
                Chip(t("NO SHIP UNDER CONTROL · SHOWING PLACEHOLDERS"), tone = AvTone.WARN, dot = true)
                Spacer(Modifier.width(6.dp))
            }
            if (expanded != null) {
                AvButton(
                    text = t("Back to deck"),
                    onClick = { expanded = null },
                    tone = BtnTone.GHOST,
                    height = 28.dp,
                    compact = true,
                )
            }
        }
        if (expanded == null) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MfdPowerPanel(ctx, ship, onCommand, Modifier.weight(1f).fillMaxHeight()) { expanded = MFD_POWER }
                    MfdShieldsPanel(state, ctx, ship, onCommand, Modifier.weight(1f).fillMaxHeight()) { expanded = MFD_SHIELDS }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MfdWeaponsPanel(snap?.weapons, Modifier.weight(1f).fillMaxHeight()) { expanded = MFD_WEAPONS }
                    MfdDamageControlPanel(state, ship, snap?.alerts?.active.orEmpty(), Modifier.weight(1f).fillMaxHeight()) {
                        expanded = MFD_DAMAGE
                    }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (expanded) {
                    MFD_POWER -> MfdPowerPanel(ctx, ship, onCommand, Modifier.fillMaxSize(), onExpand = null)
                    MFD_SHIELDS -> MfdShieldsPanel(state, ctx, ship, onCommand, Modifier.fillMaxSize(), onExpand = null)
                    MFD_WEAPONS -> MfdWeaponsPanel(snap?.weapons, Modifier.fillMaxSize(), onExpand = null)
                    else -> MfdDamageControlPanel(
                        state,
                        ship,
                        snap?.alerts?.active.orEmpty(),
                        Modifier.fillMaxSize(),
                        onExpand = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun MfdHeader(
    title: String,
    chipText: String,
    chipTone: AvTone,
    dot: Boolean = true,
    onExpand: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = AvType.cardTitle.copy(fontSize = 20.sp, lineHeight = 20.sp, letterSpacing = 1.25.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onExpand != null) {
            AvButton(
                text = t("Expand"),
                onClick = onExpand,
                tone = BtnTone.DIM,
                height = 22.dp,
                compact = true,
            )
            Spacer(Modifier.width(6.dp))
        }
        Chip(chipText, tone = chipTone, dot = dot)
    }
}

// ---------------------------------------------------------------------------------------------
// Power MFD
// ---------------------------------------------------------------------------------------------

@Composable
private fun MfdPowerPanel(
    ctx: ActionContext,
    ship: ShipInfo?,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
    onExpand: (() -> Unit)?,
) {
    val power = ship?.power
    val flightReadyAction = "v_flightready"
    val shipPowered = power?.powerplants == true
    val powerAction = ctx.powerAction(shipPowered)
    val poweredForFlight = power?.let { it.powerplants && it.engines && it.weapons && it.shieldsOn } == true
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            MfdHeader(t("POWER MFD"), t("ON/OFF groups only"), AvTone.NEUTRAL, dot = false, onExpand = onExpand)
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AvButton(
                    text = if (ctx.pending(flightReadyAction)) t("Sending…") else t("Flight ready"),
                    onClick = { onCommand(flightReadyAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (poweredForFlight) BtnTone.OK_OUTLINE else BtnTone.PRIMARY,
                    height = 30.dp,
                    compact = true,
                    enabled = ship != null && ctx.enabled(flightReadyAction),
                )
                AvButton(
                    text = when {
                        ctx.pending(powerAction) -> t("Sending…")
                        shipPowered -> t("Power off ship")
                        else -> t("Power on ship")
                    },
                    onClick = { onCommand(powerAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (shipPowered) BtnTone.CRIT_OUTLINE else BtnTone.OK_OUTLINE,
                    height = 30.dp,
                    compact = true,
                    enabled = power != null && ctx.enabled(powerAction),
                )
            }
            Spacer(Modifier.height(5.dp))
            MfdPowerRow(t("Shields"), power?.shieldsOn, "v_power_set_shields_on", "v_power_set_shields_off", true, ctx, onCommand)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            MfdPowerRow(t("Weapons"), power?.weapons, "v_power_set_weapons_on", "v_power_set_weapons_off", false, ctx, onCommand)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            MfdPowerRow(t("Engines"), power?.engines, "v_power_set_thrusters_on", "v_power_set_thrusters_off", true, ctx, onCommand)
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MfdStateCell(t("Reactors"), power?.powerplants, Modifier.weight(1f))
                MfdStateCell(t("Coolers"), power?.coolers, Modifier.weight(1f))
                MfdStateCell(t("Life support"), power?.lifeSupport, Modifier.weight(1f))
            }
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MfdStateCell(t("Gravity"), power?.gravityGenerators, Modifier.weight(1f))
                MfdStateCell(t("Sensors"), power?.sensors, Modifier.weight(1f))
                MfdStateCell(t("Shield emitters"), power?.shieldEmitters, Modifier.weight(1f))
            }
            Spacer(Modifier.height(7.dp))
            Text(
                t("Reactor, cooler, life support, gravity and sensor states are read-only from telemetry."),
                style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, lineHeight = 10.sp),
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun MfdPowerRow(
    label: String,
    on: Boolean?,
    onAction: String,
    offAction: String,
    emphasizeOff: Boolean,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
) {
    val pending = ctx.eitherPending(onAction, offAction)
    val action = if (on == true) offAction else onAction
    val enabled = on != null && ctx.enabled(action)
    val stateColor = when {
        on == null -> Av.Dim
        on -> Av.Ok
        emphasizeOff -> Av.Crit
        else -> Av.Dim
    }
    Row(
        Modifier.fillMaxWidth().height(31.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label.uppercase(Locale.ITALIAN),
            style = AvType.rowTitle.copy(
                fontSize = 18.sp,
                letterSpacing = 0.9.sp,
                color = if (on == false && emphasizeOff) Color(0xFFFFD7D3) else if (on == null) Av.Dim else Av.Text,
            ),
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    pending -> t("Sending…")
                    on == true -> "ON"
                    on == false -> "OFF"
                    else -> EM_DASH
                },
                style = AvType.mono.copy(
                    fontSize = 8.sp,
                    color = if (pending) Av.Ok else stateColor,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.width(7.dp))
            StarSwitch(
                checked = on == true,
                onCheckedChange = { onCommand(action, null) },
                enabled = enabled && !pending,
                tone = if (on == false && emphasizeOff) AvTone.CRIT else AvTone.OK,
            )
        }
    }
}

@Composable
private fun MfdStateCell(label: String, on: Boolean?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .height(29.dp)
            .background(Color(0x0AFFFFFF), RoundedCornerShape(2.dp))
            .padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label.uppercase(Locale.ITALIAN),
            style = AvType.mono.copy(fontSize = 6.8.sp, color = Av.Dim, letterSpacing = 0.25.sp, lineHeight = 8.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            when (on) {
                true -> "ON"
                false -> "OFF"
                null -> EM_DASH
            },
            style = AvType.mono.copy(
                fontSize = 7.8.sp,
                color = if (on == true) Av.Ok else Av.Dim,
                fontWeight = FontWeight.Medium,
                lineHeight = 9.sp,
            ),
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Shields MFD
// ---------------------------------------------------------------------------------------------

@Composable
private fun MfdShieldsPanel(
    state: UiState,
    ctx: ActionContext,
    ship: ShipInfo?,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
    onExpand: (() -> Unit)?,
) {
    val power = ship?.power
    val shields = ship?.shields
    val powered = ship != null && power?.shieldGenerators == true && power.shieldEmitters
    val level = shields?.level
    val rule = mfdRule(state, "shield.low")
    val tone = when {
        ship == null -> AvTone.NEUTRAL
        !powered -> AvTone.CRIT
        else -> mfdThreshold(level, rule)
    }
    val status = when {
        ship == null || power == null || shields == null -> EM_DASH to AvTone.NEUTRAL
        !powered -> "OFF" to AvTone.CRIT
        tone == AvTone.CRIT -> t("CRITICAL") to AvTone.CRIT
        tone == AvTone.WARN -> t("WARNING") to AvTone.WARN
        else -> t("NOMINAL") to AvTone.OK
    }
    val rearm = "v_power_set_shields_on"
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            MfdHeader(t("SHIELDS MFD"), status.first, status.second, dot = ship != null, onExpand = onExpand)
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (powered) ratioPercent(level) else EM_DASH,
                        style = AvType.number.copy(
                            fontSize = 42.sp,
                            lineHeight = 40.sp,
                            color = when (tone) {
                                AvTone.CRIT -> Av.Crit
                                AvTone.WARN -> Av.Warn
                                AvTone.NEUTRAL -> Av.Dim
                                else -> Av.Text
                            },
                        ),
                    )
                    if (powered) {
                        Spacer(Modifier.width(7.dp))
                        Text(
                            t("overall shield level"),
                            style = AvType.mono.copy(fontSize = 7.4.sp, color = Av.Dim, lineHeight = 10.sp),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
                if (ship != null && !powered) {
                    AvButton(
                        text = if (ctx.pending(rearm)) t("Sending…") else t("Re-arm shields"),
                        onClick = { onCommand(rearm, null) },
                        tone = BtnTone.CRIT_OUTLINE,
                        height = 29.dp,
                        compact = true,
                        enabled = ctx.enabled(rearm),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            SegmentGauge(
                value = if (powered) level else null,
                segments = 24,
                color = when (tone) {
                    AvTone.CRIT -> Av.Crit
                    AvTone.WARN -> Av.Warn
                    AvTone.NEUTRAL -> Av.Dim
                    else -> Av.Ok
                },
                height = 10.dp,
            )
            Spacer(Modifier.height(7.dp))
            val faces = shields?.faces.orEmpty()
            val labels = when (faces.size) {
                4 -> listOf("FRONT", "BACK", "LEFT", "RIGHT")
                2 -> listOf("FRONT", "BACK")
                1 -> listOf("BUBBLE")
                else -> listOf("FRONT", "BACK", "LEFT", "RIGHT")
            }
            if (faces.isEmpty()) {
                Text(
                    if (ship == null) t("No ship under control: shield faces will appear here.")
                    else if (!powered) t("Shield generators are off: no face data.")
                    else t("The game did not send shield face data."),
                    style = AvType.body.copy(fontSize = 10.sp, color = Av.Muted),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    faces.chunked(2).forEachIndexed { rowIndex, pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEachIndexed { colIndex, value ->
                                val labelKey = labels.getOrElse(rowIndex * 2 + colIndex) { EM_DASH }
                                val ft = mfdThreshold(value, null).let { if (it == AvTone.NEUTRAL) AvTone.OK else it }
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        t(labelKey),
                                        style = AvType.button.copy(fontSize = 7.6.sp, letterSpacing = 0.8.sp, color = Av.Muted),
                                        modifier = Modifier.width(48.dp),
                                        maxLines = 1,
                                    )
                                    LinearBar(
                                        fraction = if (powered) value else null,
                                        color = if (powered) ft.color() else Av.Dim,
                                        height = 4.dp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (powered) ratioPercent(value) else EM_DASH,
                                        style = AvType.mono.copy(
                                            fontSize = 8.4.sp,
                                            color = if (powered) Av.Text2 else Av.Dim,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        modifier = Modifier.width(32.dp),
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                t("Levels are relative to maximum shield capacity; faces follow the ship layout (1, 2 or 4 sectors)."),
                style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, lineHeight = 10.sp),
                maxLines = 2,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Weapons MFD
// ---------------------------------------------------------------------------------------------

@Composable
private fun MfdWeaponsPanel(weapons: WeaponsInfo?, modifier: Modifier = Modifier, onExpand: (() -> Unit)?) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            val total = weapons?.items?.size ?: 0
            val ready = weapons?.items?.count { it.readyToFire } ?: 0
            val allReadyOff = weapons != null && total > 0 && ready == 0
            MfdHeader(
                t("WEAPONS MFD"),
                weapons?.presetName?.ifBlank { EM_DASH } ?: EM_DASH,
                when {
                    weapons == null -> AvTone.NEUTRAL
                    allReadyOff -> AvTone.WARN
                    else -> AvTone.OK
                },
                dot = weapons != null,
                onExpand = onExpand,
            )
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "$ready / $total",
                        style = AvType.number.copy(
                            fontSize = 34.sp,
                            lineHeight = 32.sp,
                            color = if (allReadyOff) Av.Warn else if (weapons == null) Av.Dim else Av.Text,
                        ),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        t("weapons ready"),
                        style = AvType.mono.copy(fontSize = 7.6.sp, color = Av.Dim),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(
                        "${t("DECOY")} ${weapons?.decoy?.let { String.format(Locale.US, "%02d", it) } ?: EM_DASH}",
                        tone = if (weapons?.decoy == 0) AvTone.CRIT else AvTone.NEUTRAL,
                        mono = true,
                    )
                    Chip(
                        "${t("NOISE")} ${weapons?.noise?.let { String.format(Locale.US, "%02d", it) } ?: EM_DASH}",
                        tone = if (weapons?.noise == 0) AvTone.CRIT else AvTone.NEUTRAL,
                        mono = true,
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            if (weapons == null) {
                Text(
                    t("Weapon data appears when the game exposes weapon controls for your seat."),
                    style = AvType.body.copy(fontSize = 10.sp, color = Av.Muted),
                )
            } else {
                weapons.items.take(4).forEachIndexed { index, item ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
                    Row(Modifier.fillMaxWidth().height(25.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            String.format(Locale.US, "%02d", index + 1),
                            style = AvType.mono.copy(fontSize = 7.5.sp, color = Av.Dim),
                            modifier = Modifier.width(20.dp),
                        )
                        Text(
                            item.name.ifBlank { t("Unnamed weapon") },
                            style = AvType.cardTitle.copy(
                                fontSize = 16.sp,
                                letterSpacing = 0.55.sp,
                                color = if (item.isPowered) Av.Text else Av.Muted,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (item.readyToFire) t("READY") else if (!item.isPowered) t("OFF") else t("NOT READY"),
                            style = AvType.button.copy(
                                fontSize = 7.8.sp,
                                letterSpacing = 0.8.sp,
                                color = if (item.readyToFire) Av.Ok else if (!item.isPowered) Av.Dim else Av.Warn,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                if (weapons.items.size > 4) {
                    Text(
                        t("+%d more weapons in this group", weapons.items.size - 4),
                        style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                val s = weapons.settings
                val summary = t(
                    "Gimbal: %s · Pips: %s · Staggered fire: %s",
                    if (s.gimbalsLocked) t("LOCKED") else t("FREE"),
                    if (s.useLagPips) "LAG" else "LEAD",
                    if (s.staggeredFire) "ON" else "OFF",
                )
                Text(
                    summary.uppercase(Locale.ITALIAN),
                    style = AvType.mono.copy(fontSize = 7.4.sp, color = Av.Muted, letterSpacing = 0.35.sp, lineHeight = 10.sp),
                    maxLines = 2,
                )
                Text(
                    t("Firing and deploying countermeasures are not exposed by the game API."),
                    style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, lineHeight = 10.sp),
                    modifier = Modifier.padding(top = 3.dp),
                    maxLines = 2,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Damage Control MFD (read-only)
// ---------------------------------------------------------------------------------------------

@Composable
private fun MfdDamageControlPanel(
    state: UiState,
    ship: ShipInfo?,
    activeAlerts: List<Alert>,
    modifier: Modifier = Modifier,
    onExpand: (() -> Unit)?,
) {
    val hull = ship?.health
    val hullRule = mfdRule(state, "hull.low")
    val hullTone = mfdThreshold(hull, hullRule)
    val criticalCount = activeAlerts.count { it.severity == "critical" }
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            MfdHeader(
                t("DAMAGE CONTROL MFD"),
                t("READ ONLY"),
                if (criticalCount > 0) AvTone.CRIT else AvTone.NEUTRAL,
                dot = criticalCount > 0,
                onExpand = onExpand,
            )
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        t("HULL"),
                        style = AvType.button.copy(fontSize = 8.2.sp, letterSpacing = 1.0.sp, color = Av.Muted),
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (hull == null) EM_DASH else "${(hull.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                        style = AvType.number.copy(
                            fontSize = 34.sp,
                            lineHeight = 31.sp,
                            color = when (hullTone) {
                                AvTone.CRIT -> Av.Crit
                                AvTone.WARN -> Av.Warn
                                AvTone.NEUTRAL -> Av.Dim
                                else -> Av.Text
                            },
                        ),
                    )
                }
                Text(
                    when {
                        criticalCount == 1 -> t("1 critical alarm active")
                        criticalCount > 1 -> t("%d critical alarms active", criticalCount)
                        else -> t("no critical alarms active")
                    },
                    style = AvType.mono.copy(
                        fontSize = 7.8.sp,
                        color = if (criticalCount > 0) Av.Crit else Av.Dim,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(5.dp))
            SegmentGauge(
                value = hull,
                segments = 24,
                color = when (hullTone) {
                    AvTone.CRIT -> Av.Crit
                    AvTone.WARN -> Av.Warn
                    AvTone.NEUTRAL -> Av.Dim
                    else -> Av.Ok
                },
                height = 9.dp,
            )
            Spacer(Modifier.height(7.dp))
            Text(t("SUBSYSTEM ANNUNCIATORS"), style = AvType.button.copy(fontSize = 7.8.sp, letterSpacing = 0.95.sp, color = Av.Muted))
            Spacer(Modifier.height(4.dp))
            val ann = ship?.annunciators
            val entries = listOf(
                "PWR" to ann?.pwr,
                "WPN" to ann?.wpn,
                "THR" to ann?.thr,
                "SHLD" to ann?.shld,
                "COOL" to ann?.cool,
                "QDRV" to ann?.qdrv,
                "RADR" to ann?.radr,
                "PROX" to ann?.prox,
                "HIT" to ann?.hit,
                "MISL" to ann?.misl,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                entries.chunked(5).forEach { rowEntries ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowEntries.forEach { (label, raw) ->
                            MfdAnnunciatorCell(label, raw, Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MfdModeReadout(t("MASTER"), masterModeLabel(ship?.masterMode?.mode), Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                MfdModeReadout(t("OPERATOR"), operatorModeLabel(state.snapshot?.actor?.operatorMode), Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().background(Av.InfoSoft, RoundedCornerShape(2.dp)).padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    t("The game API exposes only overall hull health and annunciators. Component repairs and Repair All are not available to StarPanels, so no repair button is shown."),
                    style = AvType.body.copy(fontSize = 9.2.sp, color = Av.Text2, lineHeight = 12.sp),
                    maxLines = 3,
                )
            }
        }
    }
}

@Composable
private fun MfdModeReadout(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.height(24.dp).background(Color(0x0AFFFFFF), RoundedCornerShape(2.dp)).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = AvType.mono.copy(fontSize = 6.8.sp, color = Av.Dim, letterSpacing = 0.4.sp))
        Text(value, style = AvType.mono.copy(fontSize = 8.sp, color = Av.Text2, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun MfdAnnunciatorCell(label: String, raw: String?, modifier: Modifier = Modifier) {
    val tone = when (raw) {
        "NOMINAL" -> AvTone.OK
        "MINOR_FLASHING", "MINOR_ON" -> AvTone.WARN
        "MAJOR_FLASHING", "MAJOR_ON" -> AvTone.CRIT
        else -> AvTone.NEUTRAL
    }
    Column(
        modifier
            .height(34.dp)
            .background(tone.soft(), RoundedCornerShape(2.dp))
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            style = AvType.mono.copy(fontSize = 6.8.sp, color = Av.Dim, letterSpacing = 0.35.sp, lineHeight = 8.sp),
            maxLines = 1,
        )
        Text(
            annunciatorLabel(raw),
            style = AvType.button.copy(
                fontSize = 8.2.sp,
                letterSpacing = 0.45.sp,
                color = if (raw == null) Av.Dim else tone.color(),
            ),
            maxLines = 1,
        )
    }
}
