package gg.starpanels.app.ui.screens

import gg.starpanels.app.ui.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.data.IfcsInfo
import gg.starpanels.app.data.PowerInfo
import gg.starpanels.app.data.ShipInfo
import gg.starpanels.app.data.UiState
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.components.AvButton
import gg.starpanels.app.ui.components.BtnTone
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.EmptyTelemetryPanel
import gg.starpanels.app.ui.components.Eyebrow
import gg.starpanels.app.ui.components.Kicker
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.components.StarSwitch
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType

@Composable
fun SystemsScreen(state: UiState, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val ship = state.snapshot?.ship
    if (state.snapshot == null || ship == null) {
        EmptyTelemetryPanel(
            title = t("Systems unavailable"),
            detail = t("Power, IFCS and annunciators come from ship telemetry once you take control."),
            modifier = modifier,
        )
        return
    }
    val ctx = ActionContext(state)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            PowerControlsCard(state, ship.power, ctx, onCommand, Modifier.fillMaxWidth().weight(1.06f))
            OnboardSystemsCard(ship.power, Modifier.fillMaxWidth().weight(0.80f))
        }
        IfcsCard(ship.flight?.ifcs, ctx, onCommand, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun PowerControlsCard(
    state: UiState,
    power: PowerInfo?,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Power"))
                Chip(t("Allowlisted commands"), tone = AvTone.OK, dot = true)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                t("Flight Ready powers the ship up for flight; each switch sends the opposite command to the state read from telemetry."),
                style = AvType.body.copy(fontSize = 9.8.sp, color = Av.Dim, lineHeight = 13.sp),
                maxLines = 2,
            )
            Spacer(Modifier.height(6.dp))
            val flightReadyAction = "v_flightready"
            val flightReadyPending = ctx.pending(flightReadyAction)
            val flightReadyLikely = power?.let { it.powerplants && it.engines && it.weapons && it.shieldsOn } == true
            val shipPowered = power?.powerplants == true
            val powerAction = ctx.powerAction(shipPowered)
            val powerPending = ctx.pending(powerAction)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                AvButton(
                    text = if (flightReadyPending) t("Sending…") else "Flight ready",
                    onClick = { onCommand(flightReadyAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (flightReadyLikely) BtnTone.OK_OUTLINE else BtnTone.PRIMARY,
                    height = 36.dp,
                    compact = true,
                    enabled = ctx.enabled(flightReadyAction),
                    leading = Icons.Outlined.FlightTakeoff,
                )
                AvButton(
                    text = when {
                        powerPending -> t("Sending…")
                        shipPowered -> t("Power off ship")
                        else -> t("Power on ship")
                    },
                    onClick = { onCommand(powerAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (shipPowered) BtnTone.CRIT_OUTLINE else BtnTone.OK_OUTLINE,
                    height = 36.dp,
                    compact = true,
                    enabled = power != null && ctx.enabled(powerAction),
                )
            }
            Spacer(Modifier.height(5.dp))
            PowerRow(
                label = t("Shields"), detail = t("generators + emitters"),
                on = power?.shieldsOn,
                onAction = "v_power_set_shields_on", offAction = "v_power_set_shields_off",
                ctx = ctx, emphasizeOff = true, onCommand = onCommand, modifier = Modifier.weight(1f),
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            PowerRow(
                label = t("Weapons"), detail = t("weapon group"),
                on = power?.weapons,
                onAction = "v_power_set_weapons_on", offAction = "v_power_set_weapons_off",
                ctx = ctx, emphasizeOff = false, onCommand = onCommand, modifier = Modifier.weight(1f),
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            PowerRow(
                label = t("Engines"), detail = "propulsori",
                on = power?.engines,
                onAction = "v_power_set_thrusters_on", offAction = "v_power_set_thrusters_off",
                ctx = ctx, emphasizeOff = true, onCommand = onCommand, modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PowerRow(
    label: String,
    detail: String,
    on: Boolean?,
    onAction: String,
    offAction: String,
    ctx: ActionContext,
    emphasizeOff: Boolean,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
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
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = AvType.rowTitle.copy(fontSize = 27.sp, letterSpacing = 1.2.sp, color = if (on == false && emphasizeOff) Color(0xFFFFD7D3) else Av.Text),
                maxLines = 1,
            )
            Text(
                if (pending) t("sending command…") else detail,
                style = AvType.mono.copy(fontSize = 8.2.sp, color = if (pending) Av.Ok.copy(alpha = 0.8f) else Av.Dim, letterSpacing = 0.45.sp),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            when (on) {
                true -> "ON"
                false -> "OFF"
                null -> "—"
            },
            style = AvType.mono.copy(fontSize = 10.sp, color = stateColor, fontWeight = FontWeight.Medium, letterSpacing = 0.7.sp),
            modifier = Modifier.padding(end = 10.dp),
        )
        StarSwitch(
            checked = on == true,
            onCheckedChange = { onCommand(action, null) },
            enabled = enabled && !pending,
            tone = if (on == false && emphasizeOff) AvTone.CRIT else AvTone.OK,
            modifier = Modifier.width(58.dp).height(31.dp),
        )
    }
}

@Composable
private fun OnboardSystemsCard(power: PowerInfo?, modifier: Modifier = Modifier) {
    val entries = listOf(
        Triple(t("Reactors"), power?.powerplants, "powerplants"),
        Triple("Cooler", power?.coolers, "coolers"),
        Triple(t("Life support"), power?.lifeSupport, "life_support"),
        Triple(t("Gravity"), power?.gravityGenerators, "gravity_generators"),
        Triple(t("Sensors"), power?.sensors, "sensors"),
        Triple(t("Shield emitters"), power?.shieldEmitters, "shield_emitters"),
    )
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Onboard systems"))
                Kicker(t("state · read only"), color = Av.Dim)
            }
            Spacer(Modifier.height(7.dp))
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                entries.chunked(2).forEach { rowEntries ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowEntries.forEach { (label, on, _) ->
                            OnboardCell(label = label, on = on, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                        if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardCell(label: String, on: Boolean?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color(0x08FFFFFF))
            .border(1.dp, Av.Line, shape)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = AvType.cardTitle.copy(fontSize = 16.sp, letterSpacing = 0.8.sp, color = Av.Text2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(5.dp))
        Text(
            when (on) {
                true -> "ON"
                false -> "OFF"
                null -> "—"
            },
            style = AvType.mono.copy(fontSize = 8.6.sp, color = if (on == true) Av.Ok else Av.Dim, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
            maxLines = 1,
        )
    }
}

private data class IfcsEntry(
    val label: String,
    val detail: String,
    val action: String,
    val active: Boolean?,
)

@Composable
private fun IfcsCard(
    ifcs: IfcsInfo?,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = listOf(
        IfcsEntry(t("Coupled flight"), t("coupled"), "v_ifcs_vector_decoupling_toggle", ifcs?.coupled?.active),
        IfcsEntry("ESP", t("aim assist"), "v_ifcs_toggle_esp", ifcs?.esp?.active),
        IfcsEntry("G-Safe", t("G limit"), "v_ifcs_gsafe_toggle", ifcs?.gSafe?.active),
        IfcsEntry(t("Stability"), t("stabilization"), "v_ifcs_stability_toggle", ifcs?.stability?.active),
        IfcsEntry(t("Proximity"), t("collision assist"), "v_ifcs_proximity_assist_toggle", ifcs?.proximityAssist?.active),
        IfcsEntry(t("Gravity comp."), t("gravity compensation"), "v_ifcs_gravity_compensation_toggle", ifcs?.gravityCompensation?.active),
        IfcsEntry(t("Limiter"), t("speed limiter"), "v_ifcs_speed_limiter_toggle", ifcs?.speedLimiter?.active),
        IfcsEntry(t("IFCS core"), t("core"), "v_ifcs_core_toggle", ifcs?.core?.active),
        IfcsEntry(t("Wind comp."), t("wind compensation"), "v_ifcs_wind_compensation_toggle", ifcs?.windCompensation?.active),
    )
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("IFCS · Flight control"))
                Kicker(t("tap to change"))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                t("IFCS actions are allowlisted toggles. The state only updates when the game confirms it."),
                style = AvType.body.copy(fontSize = 9.8.sp, color = Av.Dim, lineHeight = 13.sp),
                maxLines = 2,
            )
            Spacer(Modifier.height(7.dp))
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                entries.chunked(2).forEachIndexed { rowIndex, rowEntries ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowEntries.forEach { entry ->
                            IfcsCell(
                                entry = entry,
                                ctx = ctx,
                                onCommand = onCommand,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun IfcsCell(
    entry: IfcsEntry,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(2.dp)
    val pending = ctx.pending(entry.action)
    val enabled = entry.active != null && ctx.enabled(entry.action)
    Row(
        modifier
            .clip(shape)
            .background(if (entry.active == true) Color(0x0F7FE7D0) else Color(0x08FFFFFF))
            .border(1.dp, if (entry.active == true) Av.OkLine.copy(alpha = 0.35f) else Av.Line, shape)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.label,
                style = AvType.rowTitle.copy(fontSize = 19.sp, letterSpacing = 0.85.sp, color = if (entry.active == null) Av.Dim else Av.Text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                when {
                    pending -> t("sending command…")
                    entry.active == true -> t("ON · %s", entry.detail)
                    entry.active == false -> t("OFF · %s", entry.detail)
                    else -> entry.detail
                },
                style = AvType.mono.copy(
                    fontSize = 7.3.sp,
                    color = when {
                        pending -> Av.Ok.copy(alpha = 0.8f)
                        entry.active == true -> Av.Ok.copy(alpha = 0.75f)
                        else -> Av.Dim
                    },
                    letterSpacing = 0.35.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        StarSwitch(
            checked = entry.active == true,
            onCheckedChange = { onCommand(entry.action, null) },
            enabled = enabled && !pending,
            tone = AvTone.OK,
        )
    }
}
