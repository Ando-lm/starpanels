package gg.starpanels.app.ui.components

import gg.starpanels.app.ui.t
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import gg.starpanels.app.ui.theme.MonoFamily
import java.util.Locale
import kotlin.math.roundToInt

enum class AvTone { OK, WARN, CRIT, INFO, NEUTRAL }

fun AvTone.color(): Color = when (this) {
    AvTone.OK -> Av.Ok
    AvTone.WARN -> Av.Warn
    AvTone.CRIT -> Av.Crit
    AvTone.INFO -> Av.Info
    AvTone.NEUTRAL -> Av.Text2
}

fun AvTone.soft(): Color = when (this) {
    AvTone.OK -> Av.OkSoft
    AvTone.WARN -> Av.WarnSoft
    AvTone.CRIT -> Av.CritSoft
    AvTone.INFO -> Av.InfoSoft
    AvTone.NEUTRAL -> Color(0x14FFFFFF)
}

fun AvTone.line(): Color = when (this) {
    AvTone.OK -> Av.OkLine
    AvTone.WARN -> Av.WarnLine
    AvTone.CRIT -> Av.CritLine
    AvTone.INFO -> Av.InfoLine
    AvTone.NEUTRAL -> Av.LineStrong
}

fun severityTone(severity: String): AvTone = when (severity) {
    "critical" -> AvTone.CRIT
    "warning" -> AvTone.WARN
    "info" -> AvTone.INFO
    else -> AvTone.NEUTRAL
}

/** Full-screen background: deep graphite with a teal wash from the top-right and a faint grid. */
@Composable
fun AvionicsBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Av.Ink)
            .then(
                Modifier.background(
                    Brush.verticalGradient(listOf(Color(0xFF0A1012), Color(0xFF070C0E)))
                )
            ),
        content = content,
    )
}

@Composable
fun AtmosphereOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4A2E766E), Color.Transparent),
                center = Offset(size.width * 0.94f, -size.height * 0.12f),
                radius = size.width * 0.72f,
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x12FFA046), Color.Transparent),
                center = Offset(-size.width * 0.02f, size.height * 1.08f),
                radius = size.width * 0.55f,
            )
        )
        val step = 64.dp.toPx()
        val gridColor = Color(0x0ACDE7E0)
        var x = 0f
        while (x < size.width) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
    }
}

/** Panel surface with a hairline border and optional instrument corner ticks. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    accent: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Av.PanelHi, Av.PanelLo)))
            .border(1.dp, Av.Line, shape),
    ) {
        Box(Modifier.fillMaxSize().padding(padding), content = content)
        if (accent) {
            Canvas(Modifier.fillMaxSize()) {
                val len = 9.dp.toPx()
                val sw = 1.dp.toPx()
                drawLine(Av.OkLine, Offset(0f, 0f), Offset(len, 0f), sw)
                drawLine(Av.OkLine, Offset(0f, 0f), Offset(0f, len), sw)
                drawLine(Av.LineStrong, Offset(size.width, size.height), Offset(size.width - len, size.height), sw)
                drawLine(Av.LineStrong, Offset(size.width, size.height), Offset(size.width, size.height - len), sw)
            }
        }
    }
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Av.Muted) {
    Text(text.uppercase(Locale.ITALIAN), modifier = modifier, style = AvType.eyebrow.copy(color = color), maxLines = 1)
}

@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = Av.Dim) {
    Text(text, modifier = modifier, style = AvType.kicker.copy(color = color), maxLines = 1)
}

@Composable
fun Chip(
    text: String,
    tone: AvTone = AvTone.NEUTRAL,
    modifier: Modifier = Modifier,
    dot: Boolean = false,
    mono: Boolean = false,
) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier
            .height(21.dp)
            .clip(shape)
            .background(tone.soft())
            .border(1.dp, tone.line(), shape)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (dot) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(tone.color())
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = if (mono) text else text.uppercase(Locale.ITALIAN),
            style = if (mono) {
                AvType.mono.copy(fontSize = 8.5.sp, color = tone.color(), fontWeight = FontWeight.Medium)
            } else {
                AvType.button.copy(fontSize = 8.3.sp, letterSpacing = 1.0.sp, color = tone.color())
            },
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = Av.Line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

enum class BtnTone { GHOST, PRIMARY, CRIT, CRIT_OUTLINE, WARN, DIM, OK_OUTLINE }

@Composable
fun AvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: BtnTone = BtnTone.GHOST,
    enabled: Boolean = true,
    height: Dp = 32.dp,
    compact: Boolean = false,
    leading: ImageVector? = null,
) {
    val shape = RoundedCornerShape(2.dp)
    val bg: Color
    val border: Color
    val content: Color
    if (!enabled) {
        bg = Color(0x16000000)
        border = Av.Line
        content = Av.Dim.copy(alpha = 0.7f)
    } else {
        when (tone) {
            BtnTone.PRIMARY -> { bg = Av.Ok; border = Av.Ok; content = Av.OkInk }
            BtnTone.CRIT -> { bg = Av.Crit; border = Av.Crit; content = Av.CritInk }
            BtnTone.CRIT_OUTLINE -> { bg = Av.CritSoft; border = Av.CritLine; content = Av.CritText }
            BtnTone.WARN -> { bg = Av.WarnSoft; border = Av.WarnLine; content = Av.Warn }
            BtnTone.GHOST -> { bg = Color(0x73080D0F); border = Av.LineStrong; content = Av.Text2 }
            BtnTone.DIM -> { bg = Color.Transparent; border = Av.Line; content = Av.Muted }
            BtnTone.OK_OUTLINE -> { bg = Av.OkSoft; border = Av.OkLine; content = Av.Ok }
        }
    }
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            Icon(leading, contentDescription = null, tint = content, modifier = Modifier.size(if (compact) 13.dp else 14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text.uppercase(Locale.ITALIAN),
            style = AvType.button.copy(fontSize = if (compact) 8.6.sp else 9.5.sp, color = content),
            maxLines = 1,
            softWrap = false,
        )
    }
}

data class SegOption(
    val label: String,
    val selected: Boolean,
    val enabled: Boolean = true,
    val tone: AvTone = AvTone.OK,
    val onClick: () -> Unit,
)

@Composable
fun Segmented(options: List<SegOption>, modifier: Modifier = Modifier, height: Dp = 32.dp) {
    val outer = RoundedCornerShape(2.dp)
    val inner = RoundedCornerShape(1.dp)
    Row(
        modifier = modifier
            .height(height)
            .clip(outer)
            .background(Color(0x38000000))
            .border(1.dp, Av.Line, outer)
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val contentColor = when {
                option.selected -> option.tone.color()
                option.enabled -> Av.Dim
                else -> Av.Dim.copy(alpha = 0.45f)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(horizontal = 1.dp)
                    .clip(inner)
                    .background(if (option.selected) option.tone.soft() else Color.Transparent)
                    .border(1.dp, if (option.selected) option.tone.line() else Color.Transparent, inner)
                    .clickable(enabled = option.enabled && !option.selected, onClick = option.onClick)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.label.uppercase(Locale.ITALIAN),
                    style = AvType.button.copy(fontSize = 8.2.sp, letterSpacing = 0.75.sp, color = contentColor),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun StarSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: AvTone = AvTone.OK,
) {
    val shape = CircleShape
    val outline = if (checked) tone.line() else Av.LineStrong
    val bg = if (checked) tone.soft() else Color(0x46000000)
    val knob = if (checked) tone.color() else Color(0xFF4E5D59)
    Box(
        modifier = modifier
            .size(46.dp, 25.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, outline, shape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(17.dp)
                .clip(CircleShape)
                .background(if (enabled) knob else knob.copy(alpha = 0.45f))
        )
    }
}

/** Segmented gauge: one block per segment, lit blocks coloured. */
@Composable
fun SegmentGauge(
    value: Float?,
    segments: Int,
    modifier: Modifier = Modifier,
    color: Color = Av.Ok,
    height: Dp = 10.dp,
    gap: Dp = 3.dp,
) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val safe = if (value == null || !value.isFinite()) 0f else value.coerceIn(0f, 1f)
        val onCount = (safe * segments).roundToInt()
        val gapPx = gap.toPx()
        val segW = (size.width - gapPx * (segments - 1)) / segments
        val radius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        for (i in 0 until segments) {
            val x = i * (segW + gapPx)
            drawRoundRect(
                color = if (i < onCount) color else Color(0x13FFFFFF),
                topLeft = Offset(x, 0f),
                size = Size(segW.coerceAtLeast(1f), size.height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
fun LinearBar(
    fraction: Float?,
    modifier: Modifier = Modifier,
    color: Color = Av.Ok,
    height: Dp = 4.dp,
) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val safe = if (fraction == null || !fraction.isFinite()) 0f else fraction.coerceIn(0f, 1f)
        drawRoundRect(color = Color(0x14FFFFFF), cornerRadius = CornerRadius(size.height / 2f), size = size)
        if (safe > 0f) {
            drawRoundRect(color = color, cornerRadius = CornerRadius(size.height / 2f), size = Size(size.width * safe, size.height))
        }
    }
}

@Composable
fun Logo(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val hex = Path().apply {
            moveTo(w * 0.5f, h * 0.05f)
            lineTo(w * 0.91f, h * 0.27f)
            lineTo(w * 0.91f, h * 0.73f)
            lineTo(w * 0.5f, h * 0.95f)
            lineTo(w * 0.09f, h * 0.73f)
            lineTo(w * 0.09f, h * 0.27f)
            close()
        }
        drawPath(hex, Color(0x127FE7D0))
        drawPath(hex, Color(0x73C6DED8), style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Miter))
        val peak = Path().apply {
            moveTo(w * 0.26f, h * 0.62f)
            lineTo(w * 0.41f, h * 0.36f)
            lineTo(w * 0.5f, h * 0.51f)
            lineTo(w * 0.59f, h * 0.27f)
            lineTo(w * 0.75f, h * 0.64f)
        }
        drawPath(peak, Av.Ok, style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(Color(0x8CC6DED8), Offset(w * 0.27f, h * 0.74f), Offset(w * 0.74f, h * 0.74f), strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
    }
}

/** Thin-track slider matching the rule editor in the mockup. Values are stepped and clamped. */
@Composable
fun AvSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    tone: Color,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val currentOnChange by rememberUpdatedState(onChange)
    fun updateFromX(x: Float) {
        val frac = (x / widthPx.coerceAtLeast(1)).coerceIn(0f, 1f)
        val raw = valueRange.start + frac * (valueRange.endInclusive - valueRange.start)
        val snapped = (kotlin.math.round(raw / step) * step).coerceIn(valueRange.start, valueRange.endInclusive)
        currentOnChange(snapped)
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { widthPx = it.width }
            .then(
                Modifier.pointerInput(enabled, valueRange, step) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        updateFromX(down.position.x)
                        down.consume()
                        drag(down.id) { change ->
                            updateFromX(change.position.x)
                            change.consume()
                        }
                    }
                }
            )
    ) {
        val cy = size.height / 2f
        val usable = size.width - 16.dp.toPx()
        val startX = 8.dp.toPx()
        val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
        val frac = if (valueRange.endInclusive > valueRange.start) {
            (clamped - valueRange.start) / (valueRange.endInclusive - valueRange.start)
        } else 0f
        val knobX = startX + usable * frac
        val trackColor = Color(0x16FFFFFF).let { if (enabled) it else it.copy(alpha = 0.08f) }
        val toneColor = if (enabled) tone else tone.copy(alpha = 0.35f)
        drawLine(trackColor, Offset(startX, cy), Offset(startX + usable, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(toneColor, Offset(startX, cy), Offset(knobX, cy), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(color = Av.PanelSolid, radius = 6.5.dp.toPx(), center = Offset(knobX, cy))
        drawCircle(color = toneColor, radius = 6.5.dp.toPx(), center = Offset(knobX, cy), style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun StepperBox(
    text: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueWidth: Dp = 68.dp,
) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier = modifier.height(30.dp).clip(shape).background(Color(0x26000000)).border(1.dp, Av.Line, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(28.dp).fillMaxSize().clickable(enabled = enabled, onClick = onMinus),
            contentAlignment = Alignment.Center,
        ) {
            Text("−", style = androidx.compose.ui.text.TextStyle(fontFamily = MonoFamily, fontSize = 15.sp, color = if (enabled) Av.Text2 else Av.Dim.copy(alpha = 0.5f)))
        }
        Box(Modifier.width(1.dp).height(16.dp).background(Av.Line))
        Box(Modifier.width(valueWidth).fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text, style = AvType.mono.copy(fontSize = 10.5.sp, color = if (enabled) Av.Text else Av.Dim.copy(alpha = 0.6f), fontWeight = FontWeight.Medium), maxLines = 1)
        }
        Box(Modifier.width(1.dp).height(16.dp).background(Av.Line))
        Box(
            Modifier.width(28.dp).fillMaxSize().clickable(enabled = enabled, onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) {
            Text("+", style = androidx.compose.ui.text.TextStyle(fontFamily = MonoFamily, fontSize = 14.sp, color = if (enabled) Av.Text2 else Av.Dim.copy(alpha = 0.5f)))
        }
    }
}

/** Centered placeholder for pages that need a vehicle (or another block) that telemetry has not sent. */
@Composable
fun EmptyTelemetryPanel(title: String, detail: String, modifier: Modifier = Modifier) {
    Panel(modifier = modifier.fillMaxSize(), padding = PaddingValues(28.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Kicker(t("TELEMETRY UNAVAILABLE"), color = Av.Dim)
            Spacer(Modifier.height(10.dp))
            Text(title, style = AvType.cardTitle.copy(fontSize = 28.sp, letterSpacing = 1.8.sp), textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(detail, style = AvType.body, textAlign = TextAlign.Center, modifier = Modifier.width(420.dp))
        }
    }
}

@Composable
fun ValueOrDash(value: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    Text(value.ifEmpty { "—" }, modifier = modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Formats a ratio 0..1 as an integer percentage, or a dash when absent. */
fun ratioOrDash(value: Float?): String = if (value == null) "—" else "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%"
