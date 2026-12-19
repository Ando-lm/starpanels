package gg.starpanels.app.ui.screens

import gg.starpanels.app.ui.t
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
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
import gg.starpanels.app.data.QuantumInfo
import gg.starpanels.app.data.RuleConfig
import gg.starpanels.app.data.UiState
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.EM_DASH
import gg.starpanels.app.ui.components.AvButton
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.BtnTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.EmptyTelemetryPanel
import gg.starpanels.app.ui.components.Eyebrow
import gg.starpanels.app.ui.components.Kicker
import gg.starpanels.app.ui.components.LinearBar
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.components.SegmentGauge
import gg.starpanels.app.ui.components.color
import gg.starpanels.app.ui.distance
import gg.starpanels.app.ui.eta
import gg.starpanels.app.ui.masterModeLabel
import gg.starpanels.app.ui.operatorModeLabel
import gg.starpanels.app.ui.percentInt
import gg.starpanels.app.ui.quantumStateLabel
import gg.starpanels.app.ui.ratioPercent
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import kotlin.math.roundToInt

@Composable
fun QuantumScreen(state: UiState, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val snap = state.snapshot
    val ship = snap?.ship
    if (snap == null || ship == null) {
        EmptyTelemetryPanel(
            title = t("Quantum unavailable"),
            detail = t("Quantum drive and travel state come from the ship when the game exposes them."),
            modifier = modifier,
        )
        return
    }
    val ctx = ActionContext(state)
    val qt = ship.quantumTravel
    val masterMode = ship.masterMode?.mode
    val operatorMode = snap.actor?.operatorMode
    val qtRule = state.catalog.rules.firstOrNull { it.id == "fuel.qt.low" }
    val qtFuel = ship.flight?.instruments?.qtFuel

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuantumMainCard(
            state = state,
            qt = qt,
            qtFuel = qtFuel,
            qtRule = qtRule,
            ctx = ctx,
            onCommand = onCommand,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        Column(Modifier.width(306.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            MasterModeCard(masterMode, ctx, onCommand, Modifier.fillMaxWidth().weight(0.90f))
            OperatorModeCard(operatorMode, ctx, onCommand, Modifier.fillMaxWidth().weight(1.36f))
            QuantumApiNote(Modifier.fillMaxWidth().weight(0.84f))
        }
    }
}

@Composable
private fun QuantumMainCard(
    state: UiState,
    qt: QuantumInfo?,
    qtFuel: Float?,
    qtRule: RuleConfig?,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val qState = qt?.state
    val tone = when (qState) {
        "IDLE", "TRAVELING" -> AvTone.OK
        "ALIGNING" -> AvTone.INFO
        "COOLDOWN" -> AvTone.WARN
        else -> AvTone.NEUTRAL
    }
    val active = qState == "ALIGNING" || qState == "TRAVELING"
    val toggleAction = "v_toggle_qdrive_engagement"
    val spool = qt?.spool ?: 0f
    val calib = qt?.calibration ?: 0f
    val qtWarn = qtRule?.warningThreshold ?: 0.20f
    val qtCrit = qtRule?.criticalThreshold ?: 0.05f
    val fuelTone = when {
        qtFuel == null -> AvTone.NEUTRAL
        qtFuel <= qtCrit -> AvTone.CRIT
        qtFuel <= qtWarn -> AvTone.WARN
        else -> AvTone.OK
    }
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 20.dp, vertical = 15.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Quantum drive")
                Chip(quantumStateLabel(qState), tone = tone, dot = true)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = when (qState) {
                    "ALIGNING" -> t("ALIGNMENT")
                    "TRAVELING" -> t("TRAVELLING")
                    else -> quantumStateLabel(qState)
                },
                style = AvType.number.copy(fontSize = 62.sp, lineHeight = 58.sp, letterSpacing = 1.5.sp, color = if (qState == null) Av.Dim else Av.Text),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                qt?.destination?.let { t("Current target: %s", it) } ?: t("No target selected. The destination is chosen on the game's quantum map."),
                style = AvType.body.copy(fontSize = 11.5.sp, color = if (qt?.destination != null) Av.Ok else Av.Muted, lineHeight = 15.sp),
                maxLines = 2,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuantumMetric(t("Destination"), qt?.destination ?: EM_DASH, Modifier.weight(1.3f))
                QuantumMetric("ETA", eta(qt?.etaSeconds), Modifier.weight(0.8f))
                QuantumMetric(t("Distance"), distance(qt?.remainingDistanceM), Modifier.weight(0.95f))
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ProgressBlock("Spool", spool, Modifier.weight(1f))
                ProgressBlock(t("Calibration"), calib, Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow(t("Quantum fuel"))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        ratioPercent(qtFuel),
                        style = AvType.number.copy(fontSize = 25.sp, lineHeight = 25.sp, color = when (fuelTone) {
                            AvTone.CRIT -> Av.Crit
                            AvTone.WARN -> Av.Warn
                            AvTone.NEUTRAL -> Av.Dim
                            else -> Av.Text
                        }),
                    )
                }
                Text(
                    t("warning ≤ %d%% · critical ≤ %d%%", percentInt(qtWarn), percentInt(qtCrit)),
                    style = AvType.mono.copy(fontSize = 8.2.sp, color = Av.Dim),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(7.dp))
            SegmentGauge(
                value = qtFuel,
                segments = 30,
                color = when (fuelTone) {
                    AvTone.CRIT -> Av.Crit
                    AvTone.WARN -> Av.Warn
                    AvTone.NEUTRAL -> Av.Dim
                    else -> Av.Ok
                },
                height = 12.dp,
            )
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (active) {
                    AvButton(
                        text = if (ctx.pending(toggleAction)) t("Sending…") else t("Cancel QT"),
                        onClick = { onCommand(toggleAction, null) },
                        modifier = Modifier.weight(1f),
                        tone = BtnTone.WARN,
                        height = 44.dp,
                        enabled = ctx.enabled(toggleAction),
                    )
                } else {
                    AvButton(
                        text = if (ctx.pending(toggleAction)) t("Sending…") else t("Engage QT"),
                        onClick = { onCommand(toggleAction, null) },
                        modifier = Modifier.weight(1f),
                        tone = BtnTone.OK_OUTLINE,
                        height = 44.dp,
                        enabled = ctx.enabled(toggleAction),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                t("Engagement uses the allowlisted drive action; the displayed state is always the one confirmed by telemetry."),
                style = AvType.mono.copy(fontSize = 8.0.sp, color = Av.Dim, lineHeight = 11.sp),
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun QuantumMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0x0AFFFFFF))
            .border(1.dp, Av.Line, RoundedCornerShape(2.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp)
    ) {
        Eyebrow(label)
        Spacer(Modifier.height(5.dp))
        Text(
            value,
            style = AvType.number.copy(fontSize = 22.sp, lineHeight = 24.sp, color = if (value == EM_DASH) Av.Dim else Av.Text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProgressBlock(label: String, value: Float, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(label.uppercase(), style = AvType.eyebrow.copy(fontSize = 8.8.sp))
            Text(
                "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                style = AvType.mono.copy(fontSize = 10.sp, color = Av.Text2, fontWeight = FontWeight.Medium),
            )
        }
        Spacer(Modifier.height(7.dp))
        SegmentGauge(value = value, segments = 22, color = Av.Ok, height = 9.dp, gap = 2.5.dp)
    }
}

@Composable
private fun MasterModeCard(
    masterMode: String?,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scmAction = "v_master_mode_set_scm"
    val navAction = "v_master_mode_set_nav"
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Master mode")
                Chip(masterModeLabel(masterMode), tone = if (masterMode == "NAVIGATION") AvTone.INFO else AvTone.OK, dot = true)
            }
            Spacer(Modifier.height(4.dp))
            Text(t("SCM for close-quarters flight, NAV for navigation and quantum."), style = AvType.body.copy(fontSize = 9.8.sp, color = Av.Dim, lineHeight = 13.sp), maxLines = 2)
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AvButton(
                    text = if (ctx.pending(scmAction)) t("Sending…") else "SCM",
                    onClick = { onCommand(scmAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (masterMode == "SCM") BtnTone.OK_OUTLINE else BtnTone.GHOST,
                    height = 42.dp,
                    enabled = masterMode != "SCM" && ctx.enabled(scmAction),
                )
                AvButton(
                    text = if (ctx.pending(navAction)) t("Sending…") else "NAV",
                    onClick = { onCommand(navAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (masterMode == "NAVIGATION") BtnTone.OK_OUTLINE else BtnTone.GHOST,
                    height = 42.dp,
                    enabled = masterMode != "NAVIGATION" && ctx.enabled(navAction),
                )
            }
        }
    }
}

private data class OperatorModeOption(val label: String, val mode: String, val action: String)

@Composable
private fun OperatorModeCard(
    operatorMode: String?,
    ctx: ActionContext,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        OperatorModeOption(t("Flight"), "FLIGHT", "v_set_flight_mode"),
        OperatorModeOption("Quantum", "QUANTUM_NAVIGATION", "v_set_quantum_mode"),
        OperatorModeOption("Combat", "COMBAT", "v_set_guns_mode"),
        OperatorModeOption("Mining", "MINING", "v_set_mining_mode"),
        OperatorModeOption("Salvage", "SALVAGE", "v_set_salvage_mode"),
        OperatorModeOption("Scan", "SCANNING", "v_set_scan_mode"),
        OperatorModeOption("Refuel", "REFUEL", "v_set_refuel_mode"),
    )
    val currentAction = options.firstOrNull {
        it.mode == operatorMode || (it.mode == "COMBAT" && (operatorMode == "MISSILE" || operatorMode == "TURRET"))
    }?.action
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Operator mode"))
                Chip(operatorModeLabel(operatorMode), tone = AvTone.NEUTRAL, dot = true)
            }
            Spacer(Modifier.height(7.dp))
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                options.chunked(2).forEach { pair ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        pair.forEach { option ->
                            val selected = option.action == currentAction
                            val pending = ctx.pending(option.action)
                            val enabled = !selected && ctx.enabled(option.action)
                            val shape = RoundedCornerShape(2.dp)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(shape)
                                    .background(if (selected) Av.OkSoft else Color(0x0AFFFFFF))
                                    .border(1.dp, if (selected) Av.OkLine else Av.Line, shape)
                                    .clickable(enabled = enabled, onClick = { onCommand(option.action, null) })
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (pending) t("Sending…") else option.label.uppercase(),
                                    style = AvType.button.copy(
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.9.sp,
                                        color = when {
                                            selected -> Av.Ok
                                            !enabled -> Av.Dim.copy(alpha = 0.55f)
                                            else -> Av.Text2
                                        },
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuantumApiNote(modifier: Modifier = Modifier) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = Av.Info, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(7.dp))
                Eyebrow(t("What the API does not expose"), color = Av.Info)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                t("No route planning and no target selection: destination, ETA and distance only arrive while the drive is aligning or travelling. ") +
                    t("Range cannot be computed from the API: QT fuel remains a percentage threshold."),
                style = AvType.body.copy(fontSize = 9.9.sp, lineHeight = 13.6.sp, color = Av.Text2),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
