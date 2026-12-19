package gg.starpanels.app.ui.screens

import gg.starpanels.app.ui.t
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.FlightLand
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.HeadsetMic
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.data.ShipInfo
import gg.starpanels.app.data.Snapshot
import gg.starpanels.app.data.UiState
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.EM_DASH
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.AvButton
import gg.starpanels.app.ui.components.BtnTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.EmptyTelemetryPanel
import gg.starpanels.app.ui.components.Eyebrow
import gg.starpanels.app.ui.components.Kicker
import gg.starpanels.app.ui.components.LinearBar
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.components.StarSwitch
import gg.starpanels.app.ui.components.color
import gg.starpanels.app.ui.doorLockLabel
import gg.starpanels.app.ui.doorOpenLabel
import gg.starpanels.app.ui.fixed
import gg.starpanels.app.ui.gearLabel
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun UtilityScreen(state: UiState, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val snap = state.snapshot
    val ship = snap?.ship
    if (snap == null || ship == null) {
        EmptyTelemetryPanel(
            title = t("Utility unavailable"),
            detail = t("Lights, landing gear, doors, comms and emergency commands become available when you control a ship."),
            modifier = modifier,
        )
        return
    }
    val ctx = ActionContext(state)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            ShipUtilitiesCard(ship, ctx, onCommand, Modifier.fillMaxWidth().weight(1.34f))
            CommsCard(ctx, onCommand, Modifier.fillMaxWidth().weight(0.86f))
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            IdentityCard(snap, ship, Modifier.fillMaxWidth().weight(0.96f))
            DiagnosticsCard(snap, Modifier.fillMaxWidth().weight(0.78f))
            EmergencyCard(ctx, onCommand, Modifier.fillMaxWidth().weight(1.14f))
        }
    }
}

@Composable
private fun ShipUtilitiesCard(
    ship: ShipInfo,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lightsOn = ship.lightsEnabled
    val lightsAction = if (lightsOn) "v_lights_off" else "v_lights_on"
    val gear = ship.flight?.gear
    val gearDeployed = gear == "DEPLOYED" || gear == "DEPLOYING"
    val gearAction = "v_toggle_landing_system"
    val doors = ship.doors
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Ship"))
                Kicker(t("allowlisted commands"))
            }
            Spacer(Modifier.height(5.dp))
            UtilityToggleRow(
                title = t("Lights"), sub = t("exterior ship lights"), icon = Icons.Outlined.Lightbulb,
                on = lightsOn, action = lightsAction, ctx = ctx, pending = ctx.pending(lightsAction),
                onCommand = onCommand, modifier = Modifier.weight(0.82f),
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            UtilityToggleRow(
                title = t("Landing gear"), sub = gear?.let { t("gear state: %s", gearLabel(it).lowercase()) } ?: t("state unavailable"),
                icon = Icons.Outlined.FlightTakeoff,
                on = gearDeployed, action = gearAction, ctx = ctx,
                pending = ctx.pending(gearAction) || ctx.eitherPending("v_deploy_landing_system", "v_retract_landing_system"),
                onCommand = onCommand, modifier = Modifier.weight(0.82f),
                enabledOverride = ctx.enabled(gearAction),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().weight(1.08f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DoorControl(
                    title = t("Doors"), value = doorOpenLabel(doors?.open),
                    firstLabel = t("Open"), firstAction = "v_open_all_doors",
                    secondLabel = t("Close"), secondAction = "v_close_all_doors",
                    ctx = ctx, onCommand = onCommand, modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                DoorControl(
                    title = t("Lock"), value = doorLockLabel(doors?.lock),
                    firstLabel = t("Lock"), firstAction = "v_lock_all_doors",
                    secondLabel = t("Unlock"), secondAction = "v_unlock_all_doors",
                    ctx = ctx, onCommand = onCommand, modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun UtilityToggleRow(
    title: String,
    sub: String,
    icon: ImageVector,
    on: Boolean,
    action: String,
    ctx: ActionContext,
    pending: Boolean,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
    enabledOverride: Boolean? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (on) Av.OkSoft else Color(0x0AFFFFFF))
                .border(1.dp, if (on) Av.OkLine else Av.Line, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (on) Av.Ok else Av.Muted, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AvType.rowTitle.copy(fontSize = 23.sp, letterSpacing = 1.0.sp), maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                if (pending) t("sending command…") else sub,
                style = AvType.mono.copy(fontSize = 8.1.sp, color = if (pending) Av.Ok.copy(alpha = 0.8f) else Av.Dim, letterSpacing = 0.35.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (on) "ON" else "OFF",
            style = AvType.mono.copy(fontSize = 9.2.sp, color = if (on) Av.Ok else Av.Dim, fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(end = 9.dp),
        )
        val enabled = (enabledOverride ?: ctx.enabled(action)) && !pending
        StarSwitch(
            checked = on,
            onCheckedChange = { onCommand(action, null) },
            enabled = enabled,
            tone = AvTone.OK,
        )
    }
}

@Composable
private fun DoorControl(
    title: String,
    value: String,
    firstLabel: String,
    firstAction: String,
    secondLabel: String,
    secondAction: String,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(2.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color(0x0AFFFFFF))
            .border(1.dp, Av.Line, shape)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AvType.cardTitle.copy(fontSize = 18.sp, letterSpacing = 0.9.sp), maxLines = 1)
            Text(value, style = AvType.mono.copy(fontSize = 8.4.sp, color = if (value == EM_DASH) Av.Dim else Av.Text2, fontWeight = FontWeight.Medium), maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AvButton(
                text = if (ctx.pending(firstAction)) "…" else firstLabel,
                onClick = { onCommand(firstAction, null) },
                modifier = Modifier.weight(1f),
                tone = BtnTone.GHOST,
                height = 29.dp,
                compact = true,
                enabled = ctx.enabled(firstAction),
            )
            AvButton(
                text = if (ctx.pending(secondAction)) "…" else secondLabel,
                onClick = { onCommand(secondAction, null) },
                modifier = Modifier.weight(1f),
                tone = BtnTone.GHOST,
                height = 29.dp,
                compact = true,
                enabled = ctx.enabled(secondAction),
            )
        }
    }
}

@Composable
private fun CommsCard(ctx: ActionContext, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Radar and comms"))
                Kicker(t("single actions"))
            }
            Spacer(Modifier.height(7.dp))
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    CommsButton(t("Radar ping"), t("0.5 s hold"), Icons.Outlined.Radar, "v_invoke_ping", 500, ctx, onCommand, Modifier.weight(1f).fillMaxHeight())
                    CommsButton(t("ATC landing"), "richiesta", Icons.Outlined.FlightLand, "v_atc_request", null, ctx, onCommand, Modifier.weight(1f).fillMaxHeight())
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    CommsButton(t("ATC cargo area"), "richiesta", Icons.Outlined.HeadsetMic, "v_atc_loading_area_request", null, ctx, onCommand, Modifier.weight(1f).fillMaxHeight())
                    CommsButton("Hail target", t("call the target"), Icons.Outlined.Campaign, "v_target_hail", null, ctx, onCommand, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun CommsButton(
    title: String,
    sub: String,
    icon: ImageVector,
    action: String,
    holdMs: Int?,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(2.dp)
    val pending = ctx.pending(action)
    val enabled = ctx.enabled(action)
    Row(
        modifier
            .clip(shape)
            .background(Color(0x0AFFFFFF))
            .border(1.dp, Av.Line, shape)
            .clickable(enabled = enabled, onClick = { onCommand(action, holdMs) })
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title.uppercase(),
                style = AvType.cardTitle.copy(fontSize = 17.sp, letterSpacing = 0.85.sp, color = if (enabled) Av.Text else Av.Dim.copy(alpha = 0.7f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (pending) t("sending command…") else sub,
                style = AvType.mono.copy(fontSize = 7.6.sp, color = if (pending) Av.Ok.copy(alpha = 0.8f) else Av.Dim),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(icon, contentDescription = null, tint = if (enabled) Av.Muted else Av.Dim.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun IdentityCard(snap: Snapshot, ship: ShipInfo, modifier: Modifier = Modifier) {
    val actor = snap.actor
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Identity and location"))
                Chip(actor?.location ?: "—", tone = AvTone.NEUTRAL, dot = actor?.location != null)
            }
            Spacer(Modifier.height(6.dp))
            InfoGridRow(t("Ship"), ship.name ?: EM_DASH, t("Manufacturer"), ship.manufacturer ?: EM_DASH)
            InfoGridRow(t("Class"), ship.className ?: EM_DASH, t("System"), actor?.locationSystem ?: EM_DASH)
            InfoGridRow(t("Seat"), actor?.seatName ?: EM_DASH, t("Jurisdiction"), actor?.jurisdiction ?: EM_DASH)
            InfoGridRow(t("Pilot"), actor?.playerName ?: EM_DASH, "CrimeStat", actor?.let { it.crimeStat.toString() } ?: EM_DASH)
        }
    }
}

@Composable
private fun InfoGridRow(leftLabel: String, leftValue: String, rightLabel: String, rightValue: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(leftLabel.uppercase(), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, letterSpacing = 0.45.sp), maxLines = 1)
            Text(leftValue, style = AvType.cardTitle.copy(fontSize = 16.sp, letterSpacing = 0.5.sp, color = Av.Text2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.weight(1f)) {
            Text(rightLabel.uppercase(), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, letterSpacing = 0.45.sp), maxLines = 1)
            Text(rightValue, style = AvType.cardTitle.copy(fontSize = 16.sp, letterSpacing = 0.5.sp, color = Av.Text2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DiagnosticsCard(snap: Snapshot, modifier: Modifier = Modifier) {
    val debug = snap.debug
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Diagnostics"))
                Chip(
                    if (debug != null) t("Debug info on") else t("Debug info off"),
                    tone = if (debug != null) AvTone.NEUTRAL else AvTone.WARN,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DiagMetric("FPS", fixed(debug?.fps, 0), Modifier.weight(1f))
                DiagMetric("Frame", debug?.frameTimeMs?.let { fixed(it, 1) + " ms" } ?: EM_DASH, Modifier.weight(1f))
                DiagMetric("Ping", debug?.pingMs?.let { fixed(it, 0) + " ms" } ?: EM_DASH, Modifier.weight(1f))
                DiagMetric("Server", debug?.serverFps?.let { fixed(it, 0) } ?: EM_DASH, Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                t("FPS and network data only arrive with Game Telemetry Debug Info = Yes; otherwise they stay as dashes."),
                style = AvType.mono.copy(fontSize = 7.4.sp, color = Av.Dim, lineHeight = 10.sp),
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun DiagMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label.uppercase(), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, letterSpacing = 0.45.sp), maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = AvType.number.copy(fontSize = 22.sp, lineHeight = 23.sp, color = if (value == EM_DASH) Av.Dim else Av.Text), maxLines = 1)
    }
}

@Composable
private fun EmergencyCard(ctx: ActionContext, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 15.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Warning, contentDescription = null, tint = Av.Crit, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Eyebrow(t("Emergency"), color = Av.CritText)
                }
                Kicker(t("hold for 1.5 s"), color = Av.Crit.copy(alpha = 0.75f))
            }
            Spacer(Modifier.height(5.dp))
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HoldToConfirmButton(t("Emergency exit"), "v_emergency_exit", ctx, onCommand, Modifier.weight(1f).fillMaxWidth())
                HoldToConfirmButton(t("Eject"), "v_eject", ctx, onCommand, Modifier.weight(1f).fillMaxWidth())
                HoldToConfirmButton(t("Self-destruct"), "v_self_destruct", ctx, onCommand, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun HoldToConfirmButton(
    label: String,
    action: String,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = ctx.enabled(action)
    val pending = ctx.pending(action)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress = remember { Animatable(0f) }
    var displayedProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pressed, enabled, pending) {
        if (pressed && enabled && !pending) {
            progress.snapTo(0f)
            coroutineScope {
                val job = launch {
                    progress.animateTo(1f, tween(1500, easing = LinearEasing)) {
                        displayedProgress = value
                    }
                    if (progress.value >= 0.999f) {
                        onCommand(action, null)
                    }
                }
                job.join()
            }
            progress.snapTo(0f)
            displayedProgress = 0f
        } else {
            progress.snapTo(0f)
            displayedProgress = 0f
        }
    }

    val shape = RoundedCornerShape(2.dp)
    val showEnabled = enabled && !pending
    Box(
        modifier
            .clip(shape)
            .background(Av.CritSoft.copy(alpha = if (showEnabled) 0.16f else 0.05f))
            .border(1.dp, if (showEnabled) Av.CritLine.copy(alpha = 0.55f) else Av.Line, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = showEnabled,
                onClick = { /* the command fires only from the hold completion above */ },
            )
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        // Hold progress fill behind the label.
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(displayedProgress.coerceIn(0f, 1f))
                .background(Av.Crit.copy(alpha = 0.32f))
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(
                    label.uppercase(),
                    style = AvType.button.copy(fontSize = 9.4.sp, letterSpacing = 1.1.sp, color = if (showEnabled) Av.CritText else Av.Dim.copy(alpha = 0.65f)),
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                LinearBar(fraction = if (pending) 1f else displayedProgress, color = Av.Crit, height = 3.dp)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    !enabled && ctx.offline -> "OFFLINE"
                    !enabled -> t("N/A")
                    pending -> t("SENDING…")
                    else -> t("HOLD")
                },
                style = AvType.mono.copy(fontSize = 8.sp, color = if (showEnabled) Av.Crit.copy(alpha = 0.9f) else Av.Dim, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
                maxLines = 1,
            )
        }
    }
}
