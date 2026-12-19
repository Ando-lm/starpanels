package gg.starpanels.app.ui.screens

import gg.starpanels.app.ui.t
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.HeadsetMic
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.data.FlightInfo
import gg.starpanels.app.data.InstrumentsInfo
import gg.starpanels.app.data.QuantumInfo
import gg.starpanels.app.data.RuleConfig
import gg.starpanels.app.data.ShipInfo
import gg.starpanels.app.data.Snapshot
import gg.starpanels.app.data.UiState
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.EM_DASH
import gg.starpanels.app.ui.altitude
import gg.starpanels.app.ui.altitudeUnit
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
import gg.starpanels.app.ui.components.StarSwitch
import gg.starpanels.app.ui.components.color
import gg.starpanels.app.ui.components.line
import gg.starpanels.app.ui.components.soft
import gg.starpanels.app.ui.distance
import gg.starpanels.app.ui.eta
import gg.starpanels.app.ui.fixed
import gg.starpanels.app.ui.gearLabel
import gg.starpanels.app.ui.masterModeLabel
import gg.starpanels.app.ui.percentInt
import gg.starpanels.app.ui.quantumStateLabel
import gg.starpanels.app.ui.ratioPercent
import gg.starpanels.app.ui.signed
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import gg.starpanels.app.ui.theme.BarlowFamily
import gg.starpanels.app.ui.theme.MonoFamily
import kotlin.math.roundToInt

@Composable
fun FlightScreen(state: UiState, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val snap = state.snapshot
    val ship = snap?.ship
    if (snap == null || ship == null) {
        EmptyTelemetryPanel(
            title = t("No ship under control"),
            detail = t("Flight data arrives when you sit at a ship's controls. The alarm centre and rules stay available."),
            modifier = modifier,
        )
        return
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            FlightInstrumentsCard(ship = ship, flight = ship.flight, modifier = Modifier.fillMaxWidth().weight(1.04f))
            FuelCard(state = state, ship = ship, flight = ship.flight, modifier = Modifier.fillMaxWidth().weight(0.67f))
            LowerRow(state = state, ship = ship, modifier = Modifier.fillMaxWidth().weight(1.36f))
        }
        Column(
            Modifier.width(296.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            QuantumCard(state = state, qt = ship.quantumTravel, masterMode = ship.masterMode?.mode, onCommand = onCommand, modifier = Modifier.fillMaxWidth().weight(0.94f))
            SystemsCard(state = state, ship = ship, onCommand = onCommand, modifier = Modifier.fillMaxWidth().weight(1.02f))
            QuickCard(state = state, ship = ship, onCommand = onCommand, modifier = Modifier.fillMaxWidth().weight(1.04f))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Flight instruments
// ---------------------------------------------------------------------------------------------

@Composable
private fun FlightInstrumentsCard(ship: ShipInfo, flight: FlightInfo?, modifier: Modifier = Modifier) {
    val inst = flight?.instruments
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .weight(1.08f)
                    .fillMaxHeight()
                    .padding(end = 14.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow(t("Speed"))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("G ", style = AvType.kicker.copy(fontSize = 8.sp))
                        Text(
                            fixed(inst?.gCurrent, 1),
                            style = AvType.mono.copy(fontSize = 8.5.sp, color = Av.Text2, fontWeight = FontWeight.Medium),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = inst?.speedKmh?.let { it.coerceAtLeast(0f).roundToInt().toString() } ?: EM_DASH,
                        style = AvType.number.copy(fontSize = 83.sp, lineHeight = 78.sp, letterSpacing = (-1.2).sp),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "km/h",
                        style = AvType.cardTitle.copy(fontSize = 17.sp, letterSpacing = 0.8.sp, color = Av.Muted, fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(bottom = 7.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                SpeedRuler(speedKmh = inst?.speedKmh)
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Av.Line))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 15.dp)
            ) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    MetricCell(t("Altitude"), altitude(inst?.altitudeM), altitudeUnit(inst?.altitudeM), Modifier.weight(1f).fillMaxHeight())
                    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 4.dp).background(Av.Line))
                    MetricCell("Radar alt", altitude(inst?.radarAltitudeM), altitudeUnit(inst?.radarAltitudeM), Modifier.weight(1f).fillMaxHeight().padding(start = 14.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    MetricCell(t("Heading"), inst?.headingDeg?.let { "${it.coerceAtLeast(0f).roundToInt() % 360}°" } ?: EM_DASH, "", Modifier.weight(1f).fillMaxHeight())
                    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 4.dp).background(Av.Line))
                    MetricCell("VSI", signed(inst?.verticalSpeedMs, 1), "m/s", Modifier.weight(1f).fillMaxHeight().padding(start = 14.dp))
                }
            }
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Eyebrow(label)
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = AvType.number.copy(fontSize = 28.sp, lineHeight = 28.sp, letterSpacing = 0.3.sp),
                maxLines = 1,
            )
            if (unit.isNotEmpty() && value != EM_DASH) {
                Spacer(Modifier.width(3.dp))
                Text(
                    unit,
                    style = AvType.cardTitle.copy(fontSize = 13.5.sp, color = Av.Muted, fontWeight = FontWeight.Medium),
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun SpeedRuler(speedKmh: Float?) {
    val fraction = ((speedKmh ?: 0f) / 1000f).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(11.dp)) {
            val w = size.width
            val majorEvery = 5
            val count = 41
            for (i in 0 until count) {
                val x = w * i / (count - 1)
                val major = i % majorEvery == 0
                val h = if (major) size.height else size.height * 0.55f
                drawLine(Color(0x80C6DED8).copy(alpha = if (major) 0.48f else 0.24f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
            }
            val nx = w * fraction
            val path = Path().apply {
                moveTo(nx, 0f)
                lineTo(nx + 5.dp.toPx(), 8.dp.toPx())
                lineTo(nx - 5.dp.toPx(), 8.dp.toPx())
                close()
            }
            drawPath(path, Av.Ok)
            drawLine(Av.Ok, Offset(nx, 6.dp.toPx()), Offset(nx, 12.dp.toPx()), strokeWidth = 1.2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0", "250", "500", "750", "1000").forEach {
                Text(it, style = AvType.mono.copy(fontSize = 7.3.sp, color = Av.Dim, lineHeight = 8.sp))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Fuels
// ---------------------------------------------------------------------------------------------

private fun findRule(state: UiState, id: String): RuleConfig? = state.catalog.rules.firstOrNull { it.id == id }

private fun thresholdTone(value: Float?, rule: RuleConfig?): AvTone {
    if (value == null) return AvTone.NEUTRAL
    val crit = rule?.criticalThreshold ?: 0.10f
    val warn = rule?.warningThreshold ?: 0.25f
    return when {
        value <= crit -> AvTone.CRIT
        value <= warn -> AvTone.WARN
        else -> AvTone.OK
    }
}

private fun thresholdChip(value: Float?, rule: RuleConfig?): Pair<String, AvTone> {
    if (value == null) return "—" to AvTone.NEUTRAL
    val crit = rule?.criticalThreshold ?: 0.10f
    val warn = rule?.warningThreshold ?: 0.25f
    return when {
        value <= crit -> t("CRITICAL") to AvTone.CRIT
        value <= warn -> t("ATTENTION") to AvTone.WARN
        else -> t("NOMINAL") to AvTone.OK
    }
}

@Composable
private fun FuelCard(state: UiState, ship: ShipInfo, flight: FlightInfo?, modifier: Modifier = Modifier) {
    val inst = flight?.instruments
    val h2Rule = findRule(state, "fuel.h2.low")
    val qtRule = findRule(state, "fuel.qt.low")
    val h2 = inst?.h2Fuel
    val qt = inst?.qtFuel
    val boost = inst?.boostReserves
    val boostCritical = inst?.boostCritical == true
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxSize()) {
            FuelBlock(
                title = "H2", subtitle = t("Hydrogen"), value = h2, tone = thresholdTone(h2, h2Rule),
                chip = thresholdChip(h2, h2Rule), rule = h2Rule, segments = 24, defaultWarn = 0.25f,
                readLine = if (h2Rule != null) t("threshold %d%%", percentInt(h2Rule.warningThreshold ?: 0.25f)) else "H2",
                modifier = Modifier.weight(1.2f).fillMaxHeight(),
            )
            Box(Modifier.width(1.dp).fillMaxHeight().background(Av.Line).padding(vertical = 2.dp))
            FuelBlock(
                title = "QT", subtitle = "Quantum fuel", value = qt, tone = thresholdTone(qt, qtRule),
                chip = thresholdChip(qt, qtRule), rule = qtRule, segments = 24, defaultWarn = 0.20f,
                readLine = if (qtRule != null) t("threshold %d%%", percentInt(qtRule.warningThreshold ?: 0.20f)) else "QT",
                modifier = Modifier.weight(1.2f).fillMaxHeight().padding(start = 14.dp).padding(end = 14.dp),
            )
            Box(Modifier.width(1.dp).fillMaxHeight().background(Av.Line).padding(vertical = 2.dp))
            FuelBlock(
                title = "Boost", subtitle = t("Reserve"), value = boost,
                tone = when {
                    boost == null -> AvTone.NEUTRAL
                    boostCritical -> AvTone.CRIT
                    else -> AvTone.OK
                },
                chip = when {
                    boost == null -> "—" to AvTone.NEUTRAL
                    boostCritical -> t("CRITICAL") to AvTone.CRIT
                    else -> t("READY") to AvTone.OK
                },
                rule = null, segments = 12, defaultWarn = 0.15f, readLine = "",
                modifier = Modifier.weight(0.82f).fillMaxHeight().padding(start = 14.dp),
            )
        }
    }
}

@Composable
private fun FuelBlock(
    title: String,
    subtitle: String,
    value: Float?,
    tone: AvTone,
    chip: Pair<String, AvTone>,
    rule: RuleConfig?,
    segments: Int,
    defaultWarn: Float,
    readLine: String,
    modifier: Modifier = Modifier,
) {
    val valueColor = when (tone) {
        AvTone.WARN -> Av.Warn
        AvTone.CRIT -> Av.Crit
        AvTone.NEUTRAL -> Av.Dim
        else -> Av.Text
    }
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(title, style = AvType.cardTitle.copy(fontSize = 17.5.sp, letterSpacing = 0.8.sp))
                Spacer(Modifier.width(6.dp))
                Text(subtitle.uppercase(), style = AvType.kicker.copy(fontSize = 7.2.sp, letterSpacing = 0.7.sp, color = Av.Dim), maxLines = 1)
            }
            Chip(chip.first, tone = chip.second)
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(ratioPercent(value), style = AvType.number.copy(fontSize = 33.sp, lineHeight = 33.sp, color = valueColor), maxLines = 1)
            if (readLine.isNotEmpty()) {
                Text(
                    readLine.uppercase(),
                    style = AvType.mono.copy(fontSize = 7.4.sp, color = if (tone == AvTone.WARN || tone == AvTone.CRIT) tone.color().copy(alpha = 0.85f) else Av.Dim, lineHeight = 10.sp),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        SegmentGauge(
            value = value,
            segments = segments,
            color = when (tone) {
                AvTone.WARN -> Av.Warn
                AvTone.CRIT -> Av.Crit
                AvTone.NEUTRAL -> Av.Dim
                else -> Av.Ok
            },
            height = 10.dp,
            gap = 2.5.dp,
        )
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val warn = rule?.warningThreshold ?: defaultWarn
            listOf(
                "0", "25", "50", "75", "100"
            ).forEach { label ->
                val isWarn = label == percentInt(warn).toString() && label != "0" && label != "100"
                Text(
                    label,
                    style = AvType.mono.copy(fontSize = 7.1.sp, color = if (isWarn) Av.Warn.copy(alpha = 0.8f) else Av.Dim, lineHeight = 8.sp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Shield + hull
// ---------------------------------------------------------------------------------------------

@Composable
private fun LowerRow(state: UiState, ship: ShipInfo, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        ShieldCard(state, ship, Modifier.weight(1.15f).fillMaxHeight())
        HullCard(state, ship, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun ShieldCard(state: UiState, ship: ShipInfo, modifier: Modifier = Modifier) {
    val power = ship.power
    val shields = ship.shields
    val powered = power?.shieldGenerators == true && power.shieldEmitters
    val level = shields?.level
    val shieldRule = findRule(state, "shield.low")
    val tone = if (!powered) AvTone.CRIT else thresholdTone(level, shieldRule)
    val statusChip = when {
        power == null || shields == null -> "—" to AvTone.NEUTRAL
        !powered -> "OFF" to AvTone.CRIT
        else -> thresholdChip(level, shieldRule)
    }
    Panel(modifier = modifier, accent = true, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow(t("Shields"))
                    if (powered && level != null) {
                        Spacer(Modifier.width(10.dp))
                        Text(ratioPercent(level), style = AvType.mono.copy(fontSize = 11.sp, color = tone.color(), fontWeight = FontWeight.Medium))
                    }
                }
                Chip(statusChip.first, tone = statusChip.second, dot = true)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ShieldGlyph(modifier = Modifier.width(88.dp).fillMaxHeight(), powered = powered, level = level ?: 0f)
                Spacer(Modifier.width(14.dp))
                val faces = shields?.faces.orEmpty()
                val labels = when (faces.size) {
                    4 -> listOf(t("FRONT"), t("BACK"), t("LEFT"), t("RIGHT"))
                    2 -> listOf(t("FRONT"), t("BACK"))
                    1 -> listOf(t("BUBBLE"))
                    else -> listOf(t("FRONT"), t("BACK"), t("LEFT"), t("RIGHT"))
                }
                val rows: List<List<Float?>> = if (faces.isEmpty()) {
                    listOf(listOf(null, null), listOf(null, null))
                } else {
                    faces.map { it as Float? }.chunked(2)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    rows.forEachIndexed { rowIndex, pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            pair.forEachIndexed { columnIndex, faceValue ->
                                val label = labels.getOrElse(rowIndex * 2 + columnIndex) { EM_DASH }
                                FaceCell(
                                    label = label,
                                    value = if (powered) ratioPercent(faceValue) else EM_DASH,
                                    enabled = powered && faceValue != null,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(tone.color()))
                Spacer(Modifier.width(7.dp))
                Text(
                    text = when {
                        power == null || shields == null -> t("Shield data unavailable")
                        !powered -> t("Generators and emitters off")
                        else -> t("Generators and emitters online")
                    },
                    style = AvType.body.copy(fontSize = 10.sp, color = if (!powered) Av.Crit.copy(alpha = 0.83f) else Av.Muted),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ShieldGlyph(modifier: Modifier = Modifier, powered: Boolean, level: Float) {
    val stroke = if (powered) Av.Ok else Av.Crit
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(top = 2.dp, bottom = 4.dp)) {
            val w = size.width
            val h = size.height
            val outer = Path().apply {
                moveTo(w * 0.5f, h * 0.02f)
                lineTo(w * 0.92f, h * 0.16f)
                lineTo(w * 0.92f, h * 0.50f)
                quadraticTo(w * 0.9f, h * 0.84f, w * 0.5f, h * 0.98f)
                quadraticTo(w * 0.1f, h * 0.84f, w * 0.08f, h * 0.50f)
                lineTo(w * 0.08f, h * 0.16f)
                close()
            }
            drawPath(
                outer,
                color = stroke.copy(alpha = if (powered) 0.78f else 0.5f),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    join = StrokeJoin.Round,
                    pathEffect = if (powered) null else PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                ),
            )
            drawPath(outer, color = stroke.copy(alpha = if (powered) 0.09f + 0.10f * level.coerceIn(0f, 1f) else 0.035f))
            drawLine(stroke.copy(alpha = 0.26f), Offset(w * 0.5f, h * 0.06f), Offset(w * 0.5f, h * 0.93f), 1.dp.toPx())
            drawLine(stroke.copy(alpha = 0.24f), Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), 1.dp.toPx())
            val inner = Path().apply {
                moveTo(w * 0.5f, h * 0.23f)
                lineTo(w * 0.77f, h * 0.32f)
                lineTo(w * 0.77f, h * 0.51f)
                quadraticTo(w * 0.75f, h * 0.72f, w * 0.5f, h * 0.83f)
                quadraticTo(w * 0.25f, h * 0.72f, w * 0.23f, h * 0.51f)
                lineTo(w * 0.23f, h * 0.32f)
                close()
            }
            drawPath(inner, Color(0x99080D0F))
            drawPath(inner, Av.Line, style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
            if (powered) {
                val cy = h * 0.5f
                drawRoundRect(
                    color = Color(0x24FFFFFF),
                    topLeft = Offset(w * 0.32f, cy + 9.dp.toPx()),
                    size = Size(w * 0.36f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
                drawRoundRect(
                    color = stroke,
                    topLeft = Offset(w * 0.32f, cy + 9.dp.toPx()),
                    size = Size(w * 0.36f * level.coerceIn(0f, 1f), 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            } else {
                drawLine(stroke.copy(alpha = 0.7f), Offset(w * 0.43f, h * 0.45f), Offset(w * 0.57f, h * 0.45f), 1.6.dp.toPx(), StrokeCap.Round)
                drawLine(stroke.copy(alpha = 0.7f), Offset(w * 0.5f, h * 0.38f), Offset(w * 0.5f, h * 0.52f), 1.6.dp.toPx(), StrokeCap.Round)
            }
        }
        if (!powered) {
            Text(
                "NO PWR",
                style = AvType.mono.copy(fontSize = 6.8.sp, letterSpacing = 1.1.sp, color = Av.Crit.copy(alpha = 0.75f), lineHeight = 8.sp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun FaceCell(label: String, value: String, enabled: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(35.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xB30B1114))
            .border(1.dp, Av.Line, RoundedCornerShape(2.dp))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = AvType.button.copy(fontSize = 7.6.sp, letterSpacing = 0.9.sp, color = Av.Dim), maxLines = 1)
        Text(
            value,
            style = AvType.cardTitle.copy(fontSize = 20.sp, lineHeight = 20.sp, color = if (enabled) Av.Ok else Av.Dim, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}

@Composable
private fun HullCard(state: UiState, ship: ShipInfo, modifier: Modifier = Modifier) {
    val health = ship.health
    val hullRule = findRule(state, "hull.low")
    val tone = thresholdTone(health, hullRule)
    val chip = when {
        health == null -> "—" to AvTone.NEUTRAL
        tone == AvTone.CRIT -> t("CRITICAL") to AvTone.CRIT
        tone == AvTone.WARN -> t("ATTENTION") to AvTone.WARN
        else -> t("INTACT") to AvTone.OK
    }
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Hull"))
                Chip(chip.first, tone = chip.second, dot = true)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = health?.let { (it.coerceIn(0f, 1f) * 100f).roundToInt().toString() } ?: EM_DASH,
                    style = AvType.number.copy(fontSize = 56.sp, lineHeight = 50.sp, letterSpacing = (-0.4).sp, color = if (tone == AvTone.CRIT) Av.Crit else Av.Text),
                )
                if (health != null) {
                    Spacer(Modifier.width(4.dp))
                    Text("%", style = AvType.cardTitle.copy(fontSize = 20.sp, color = Av.Muted, fontWeight = FontWeight.Medium), modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            SegmentGauge(
                value = health,
                segments = 18,
                color = when (tone) {
                    AvTone.CRIT -> Av.Crit
                    AvTone.WARN -> Av.Warn
                    AvTone.NEUTRAL -> Av.Dim
                    else -> Av.Ok
                },
                height = 12.dp,
            )
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    when {
                        health == null -> t("Hull data unavailable")
                        health <= (hullRule?.criticalThreshold ?: 0.15f) -> t("Hull is in critical condition")
                        health <= (hullRule?.warningThreshold ?: 0.35f) -> t("Relevant structural damage")
                        else -> t("No structural damage")
                    },
                    style = AvType.mono.copy(fontSize = 7.4.sp, color = Av.Dim, letterSpacing = 0.4.sp),
                    maxLines = 1,
                )
                Text(t("source: vehicle.health"), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim.copy(alpha = 0.75f)), maxLines = 1)
            }
            Spacer(Modifier.weight(0.7f))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Right column: quantum, systems, quick commands
// ---------------------------------------------------------------------------------------------

@Composable
private fun QuantumCard(
    state: UiState,
    qt: QuantumInfo?,
    masterMode: String?,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = ActionContext(state)
    val qState = qt?.state
    val stateTone = when (qState) {
        "IDLE", "TRAVELING" -> AvTone.OK
        "ALIGNING" -> AvTone.INFO
        "COOLDOWN" -> AvTone.WARN
        "OFF" -> AvTone.NEUTRAL
        else -> AvTone.NEUTRAL
    }
    val toggleAction = "v_toggle_qdrive_engagement"
    val active = qState == "ALIGNING" || qState == "TRAVELING"
    val spool = qt?.spool ?: 0f
    val calib = qt?.calibration ?: 0f
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Quantum drive")
                Chip(quantumStateLabel(qState), tone = stateTone, dot = true)
            }
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (qState == "TRAVELING") t("TRAVELLING") else if (qState == "ALIGNING") t("ALIGNMENT") else quantumStateLabel(qState),
                        style = AvType.cardTitle.copy(fontSize = 30.sp, lineHeight = 30.sp, letterSpacing = 1.4.sp),
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        qt?.destination?.let { t("Target %s", it) } ?: t("No target selected"),
                        style = AvType.body.copy(fontSize = 9.2.sp, color = Av.Dim, lineHeight = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    MiniBar("SPOOL", spool, Modifier.width(49.dp))
                    MiniBar("CALIB", calib, Modifier.width(49.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QtInfo(t("Destination"), qt?.destination ?: EM_DASH, Modifier.weight(1.2f))
                QtInfo("ETA", eta(qt?.etaSeconds), Modifier.weight(0.7f))
                QtInfo(t("Distance"), distance(qt?.remainingDistanceM), Modifier.weight(0.9f))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val navAction = "v_master_mode_set_nav"
                AvButton(
                    text = "NAV",
                    onClick = { onCommand(navAction, null) },
                    modifier = Modifier.width(64.dp),
                    tone = if (masterMode == "NAVIGATION") BtnTone.OK_OUTLINE else BtnTone.GHOST,
                    height = 33.dp,
                    compact = true,
                    enabled = ctx.enabled(navAction),
                )
                AvButton(
                    text = when {
                        ctx.pending(toggleAction) -> t("Sending…")
                        active -> t("Cancel QT")
                        else -> t("Engage QT")
                    },
                    onClick = { onCommand(toggleAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (active) BtnTone.WARN else BtnTone.OK_OUTLINE,
                    height = 33.dp,
                    compact = true,
                    enabled = ctx.enabled(toggleAction),
                )
            }
        }
    }
}

@Composable
private fun MiniBar(label: String, value: Float, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, lineHeight = 8.sp))
            Text("${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%", style = AvType.mono.copy(fontSize = 7.6.sp, color = Av.Text2, fontWeight = FontWeight.Medium, lineHeight = 8.sp))
        }
        Spacer(Modifier.height(5.dp))
        LinearBar(fraction = value, color = Av.Ok, height = 3.5.dp)
    }
}

@Composable
private fun QtInfo(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label.uppercase(), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, letterSpacing = 0.5.sp, lineHeight = 9.sp), maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, style = AvType.mono.copy(fontSize = 9.2.sp, color = Av.Text2, fontWeight = FontWeight.Medium, lineHeight = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SystemsCard(state: UiState, ship: ShipInfo, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val ctx = ActionContext(state)
    val power = ship.power
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Systems"))
                Kicker(t("live status"))
            }
            Spacer(Modifier.height(4.dp))
            SystemToggleRow(
                label = t("Shields"),
                detail = t("generators + emitters"),
                on = power?.shieldsOn,
                onAction = "v_power_set_shields_on",
                offAction = "v_power_set_shields_off",
                ctx = ctx,
                emphasizeOff = true,
                onCommand = onCommand,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            SystemToggleRow(
                label = t("Weapons"),
                detail = t("weapon group"),
                on = power?.weapons,
                onAction = "v_power_set_weapons_on",
                offAction = "v_power_set_weapons_off",
                ctx = ctx,
                emphasizeOff = false,
                onCommand = onCommand,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            SystemToggleRow(
                label = t("Engines"),
                detail = "propulsori",
                on = power?.engines,
                onAction = "v_power_set_thrusters_on",
                offAction = "v_power_set_thrusters_off",
                ctx = ctx,
                emphasizeOff = true,
                onCommand = onCommand,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SystemToggleRow(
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
                style = AvType.rowTitle.copy(fontSize = 21.sp, color = if (on == false && emphasizeOff) Color(0xFFFFD7D3) else Av.Text),
                maxLines = 1,
            )
            Text(
                if (pending) t("sending command…") else detail,
                style = AvType.mono.copy(fontSize = 7.4.sp, color = if (pending) Av.Ok.copy(alpha = 0.8f) else Av.Dim, letterSpacing = 0.4.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            when (on) {
                true -> "ON"
                false -> "OFF"
                null -> "—"
            },
            style = AvType.mono.copy(fontSize = 8.5.sp, color = stateColor, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
            modifier = Modifier.padding(end = 8.dp),
        )
        StarSwitch(
            checked = on == true,
            onCheckedChange = { onCommand(action, null) },
            enabled = enabled && !pending,
            tone = if (on == false && emphasizeOff) AvTone.CRIT else AvTone.OK,
        )
    }
}

@Composable
private fun QuickCard(state: UiState, ship: ShipInfo, onCommand: (String, Int?) -> Unit, modifier: Modifier = Modifier) {
    val ctx = ActionContext(state)
    val gear = ship.flight?.gear
    val lightsOn = ship.lightsEnabled
    val gearAction = "v_toggle_landing_system"
    val lightsAction = if (lightsOn) "v_lights_off" else "v_lights_on"
    val pingAction = "v_invoke_ping"
    val atcAction = "v_atc_request"
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(t("Quick commands"))
                Kicker(t("tap to send"))
            }
            Spacer(Modifier.height(4.dp))
            val flightReadyAction = "v_flightready"
            val flightReadyPending = ctx.pending(flightReadyAction)
            val poweredForFlight = ship.power?.let { it.powerplants && it.engines && it.weapons && it.shieldsOn } == true
            val shipPowered = ship.power?.powerplants == true
            val powerAction = ctx.powerAction(shipPowered)
            val powerPending = ctx.pending(powerAction)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AvButton(
                    text = if (flightReadyPending) t("Sending…") else "Flight ready",
                    onClick = { onCommand(flightReadyAction, null) },
                    modifier = Modifier.weight(1f),
                    tone = if (poweredForFlight) BtnTone.OK_OUTLINE else BtnTone.PRIMARY,
                    height = 31.dp,
                    compact = true,
                    enabled = ctx.enabled(flightReadyAction),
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
                    height = 31.dp,
                    compact = true,
                    enabled = ship.power != null && ctx.enabled(powerAction),
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    QuickButton(
                        title = t("Landing gear"),
                        sub = when {
                            ctx.pending(gearAction) -> t("Sending…")
                            gear == "DEPLOYED" -> t("EXTENDED")
                            gear != null -> t("RETRACTED")
                            else -> EM_DASH
                        },
                        icon = Icons.Outlined.FlightTakeoff,
                        highlighted = gear == "DEPLOYED",
                        enabled = ctx.enabled(gearAction),
                        onClick = { onCommand(gearAction, null) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    QuickButton(
                        title = t("Lights"),
                        sub = when {
                            ctx.pending(lightsAction) -> t("Sending…")
                            lightsOn -> "ON"
                            else -> "OFF"
                        },
                        icon = Icons.Outlined.Lightbulb,
                        highlighted = lightsOn,
                        enabled = ctx.enabled(lightsAction),
                        onClick = { onCommand(lightsAction, null) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    QuickButton(
                        title = t("Radar ping"),
                        sub = if (ctx.pending(pingAction)) t("Sending…") else t("0.5 s"),
                        icon = Icons.Outlined.Radar,
                        highlighted = false,
                        enabled = ctx.enabled(pingAction),
                        onClick = { onCommand(pingAction, 500) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    QuickButton(
                        title = "ATC",
                        sub = if (ctx.pending(atcAction)) t("Sending…") else t("REQUEST"),
                        icon = Icons.Outlined.HeadsetMic,
                        highlighted = false,
                        enabled = ctx.enabled(atcAction),
                        onClick = { onCommand(atcAction, null) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickButton(
    title: String,
    sub: String,
    icon: ImageVector,
    highlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (highlighted && enabled) Av.OkSoft else Color(0x0AFFFFFF))
            .border(1.dp, if (highlighted && enabled) Av.OkLine else Av.Line, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title.uppercase(),
                style = AvType.button.copy(fontSize = 8.8.sp, letterSpacing = 0.95.sp, color = if (!enabled) Av.Dim.copy(alpha = 0.65f) else if (highlighted) Av.Ok else Av.Text2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                sub,
                style = AvType.mono.copy(fontSize = 8.2.sp, color = if (highlighted && enabled) Av.Ok.copy(alpha = 0.82f) else if (enabled) Av.Muted else Av.Dim.copy(alpha = 0.65f), letterSpacing = 0.3.sp, lineHeight = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                !enabled -> Av.Dim.copy(alpha = 0.5f)
                highlighted -> Av.Ok
                else -> Av.Muted
            },
            modifier = Modifier.size(18.dp),
        )
    }
}
