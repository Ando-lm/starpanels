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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.data.Alert
import gg.starpanels.app.data.RuleConfig
import gg.starpanels.app.data.UiState
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.EM_DASH
import gg.starpanels.app.ui.components.AvButton
import gg.starpanels.app.ui.components.AvSlider
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.BtnTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.Eyebrow
import gg.starpanels.app.ui.components.Kicker
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.components.SegmentGauge
import gg.starpanels.app.ui.components.StarSwitch
import gg.starpanels.app.ui.components.StepperBox
import gg.starpanels.app.ui.components.color
import gg.starpanels.app.ui.components.line
import gg.starpanels.app.ui.components.soft
import gg.starpanels.app.ui.components.severityTone
import gg.starpanels.app.ui.contextTitle
import gg.starpanels.app.ui.familyTitle
import gg.starpanels.app.ui.formatDelayMs
import gg.starpanels.app.ui.formatReminder
import gg.starpanels.app.ui.percentInt
import gg.starpanels.app.ui.ruleSampleTitle
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import gg.starpanels.app.ui.timeHms
import java.util.Locale
import kotlin.math.roundToInt

private const val ALL_CONTEXTS = "inFlight,landed,onFoot,combat"

@Composable
fun LogScreen(
    state: UiState,
    onAck: (String) -> Unit,
    onSnooze: (String) -> Unit,
    onUpdateRule: (RuleConfig) -> Unit,
    onPreviewRule: (RuleConfig, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = state.snapshot
    val active = snap?.alerts?.active.orEmpty()
    val history = snap?.alerts?.history.orEmpty()
    val now = System.currentTimeMillis()
    val criticalCount = active.count { it.severity == "critical" }
    val warningCount = active.count { it.severity == "warning" }
    var filter by rememberSaveable { mutableStateOf("all") }
    val filtered = when (filter) {
        "active" -> active
        "closed" -> history
        else -> active + history
    }

    Column(modifier) {
        // page heading
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(t("ALARM CENTRE"), style = AvType.cardTitle.copy(fontSize = 31.sp, lineHeight = 30.sp, letterSpacing = 1.3.sp))
                Spacer(Modifier.width(12.dp))
                Text(
                    t("%d active · %d closed this session · updated in real time", active.size, history.size),
                    style = AvType.body.copy(fontSize = 10.5.sp, color = Av.Muted),
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(if (criticalCount == 1) t("1 critical") else t("%d critical", criticalCount), tone = if (criticalCount > 0) AvTone.CRIT else AvTone.NEUTRAL, dot = criticalCount > 0)
                Chip(if (warningCount == 1) t("1 warning") else t("%d warnings", warningCount), tone = if (warningCount > 0) AvTone.WARN else AvTone.NEUTRAL, dot = warningCount > 0)
                if (state.offline) Chip(t("Data not updated"), tone = AvTone.WARN, dot = true)
            }
        }

        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LogCard(
                state = state,
                filter = filter,
                onFilter = { filter = it },
                active = active,
                history = history,
                filtered = filtered,
                now = now,
                onAck = onAck,
                onSnooze = onSnooze,
                modifier = Modifier.weight(1.18f).fillMaxHeight(),
            )
            RuleEditorCard(
                state = state,
                onUpdateRule = onUpdateRule,
                onPreviewRule = onPreviewRule,
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun LogCard(
    state: UiState,
    filter: String,
    onFilter: (String) -> Unit,
    active: List<Alert>,
    history: List<Alert>,
    filtered: List<Alert>,
    now: Long,
    onAck: (String) -> Unit,
    onSnooze: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(modifier = modifier, padding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow(t("Session log"))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterPill(t("All"), (active.size + history.size).toString(), filter == "all") { onFilter("all") }
                    FilterPill(t("Active"), active.size.toString(), filter == "active") { onFilter("active") }
                    FilterPill(t("Closed"), history.size.toString(), filter == "closed") { onFilter("closed") }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (state.snapshot == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        if (state.offline) t("Log unavailable: no connection to the Host.") else t("Waiting for the first data from the Host…"),
                        style = AvType.body,
                    )
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        when (filter) {
                            "active" -> t("No active alarms. The ship is within the configured limits.")
                            "closed" -> t("No events closed in this session.")
                            else -> t("No events recorded yet.")
                        },
                        style = AvType.body,
                    )
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filtered.forEach { alert ->
                        LogAlertItem(alert = alert, now = now, onAck = onAck, onSnooze = onSnooze)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = Av.Dim, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    t("In-memory log only · no data leaves the local network"),
                    style = AvType.mono.copy(fontSize = 7.3.sp, color = Av.Dim),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, count: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        Modifier
            .height(25.dp)
            .clip(shape)
            .background(if (selected) Color(0x16FFFFFF) else Color.Transparent)
            .border(1.dp, if (selected) Av.LineStrong else Av.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), style = AvType.button.copy(fontSize = 8.0.sp, letterSpacing = 0.9.sp, color = if (selected) Av.Text else Av.Muted), maxLines = 1)
        Spacer(Modifier.width(5.dp))
        Text(count, style = AvType.mono.copy(fontSize = 8.3.sp, color = if (selected) Av.Text2 else Av.Dim, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun LogAlertItem(alert: Alert, now: Long, onAck: (String) -> Unit, onSnooze: (String) -> Unit) {
    val resolved = alert.status == "resolved"
    val snoozed = !resolved && alert.snoozedUntilMs?.let { it > now } == true
    val acknowledged = !resolved && !snoozed && alert.status == "acknowledged"
    val isInfo = alert.severity == "info" || alert.ruleId == "system.restored"
    val tone = when {
        resolved -> AvTone.NEUTRAL
        isInfo -> AvTone.INFO
        else -> severityTone(alert.severity)
    }
    val shape = RoundedCornerShape(2.dp)
    val barColor = if (resolved) Color(0x55C6DED8) else tone.color()
    val borderColor = when {
        resolved -> Av.Line
        isInfo -> Av.InfoLine.copy(alpha = 0.35f)
        acknowledged || snoozed -> Av.Line
        tone == AvTone.CRIT -> Av.CritLine.copy(alpha = 0.42f)
        tone == AvTone.WARN -> Av.WarnLine.copy(alpha = 0.34f)
        else -> Av.Line
    }
    val bgColors = when {
        resolved -> listOf(Color(0x0AFFFFFF), Color(0x06FFFFFF))
        acknowledged || snoozed -> listOf(Color(0x0FFFFFFF), Color(0x08FFFFFF))
        isInfo -> listOf(Color(0x168BC7FF), Color(0x08FFFFFF))
        tone == AvTone.CRIT -> listOf(Av.Crit.copy(alpha = 0.16f), Color(0x0BFFFFFF))
        tone == AvTone.WARN -> listOf(Av.Warn.copy(alpha = 0.11f), Color(0x0BFFFFFF))
        else -> listOf(Color(0x107FE7D0), Color(0x08FFFFFF))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .alpha(if (resolved) 0.62f else 1f)
            .clip(shape)
            .background(Brush.horizontalGradient(bgColors))
            .border(1.dp, borderColor, shape)
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(barColor))
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 11.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (resolved || isInfo) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                        contentDescription = null,
                        tint = barColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        alert.title.uppercase(Locale.ITALIAN),
                        style = AvType.cardTitle.copy(
                            fontSize = 19.sp,
                            lineHeight = 19.sp,
                            letterSpacing = 0.95.sp,
                            color = when {
                                resolved -> Av.Text2
                                acknowledged || snoozed -> Av.Text2
                                isInfo -> Color(0xFFD6E8F8)
                                tone == AvTone.WARN -> Av.WarnText
                                else -> Av.Text
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val source = when (alert.ruleId) {
                    "system.link", "system.restored" -> t("link")
                    else -> alert.ruleId
                }
                val whenText = if (resolved) timeHms(alert.resolvedAtMs ?: alert.createdAtMs) else timeHms(alert.createdAtMs)
                Text(
                    "$whenText · $source",
                    style = AvType.mono.copy(fontSize = 7.5.sp, color = Av.Dim, letterSpacing = 0.25.sp),
                    maxLines = 1,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    val (stateLabel, stateTone) = when {
                        resolved -> (if (isInfo) t("System") else t("Resolved")) to AvTone.NEUTRAL
                        isInfo -> t("Information") to AvTone.INFO
                        snoozed -> t("Snoozed") to AvTone.WARN
                        acknowledged -> t("Acknowledged") to AvTone.NEUTRAL
                        else -> t("Unacknowledged") to tone
                    }
                    StatePill(stateLabel, stateTone)
                    Spacer(Modifier.width(8.dp))
                    val description = when {
                        snoozed -> t("Snoozed until %s", timeHms(alert.snoozedUntilMs ?: now))
                        resolved -> {
                            val durationSec = ((alert.resolvedAtMs ?: alert.createdAtMs) - alert.createdAtMs).coerceAtLeast(0) / 1000
                            val duration = if (durationSec >= 60) "${durationSec / 60}m ${durationSec % 60}s" else "${durationSec}s"
                            if (isInfo) alert.detail else t("%s · duration %s", alert.detail, duration)
                        }
                        else -> alert.detail
                    }
                    Text(
                        description,
                        style = AvType.body.copy(fontSize = 9.8.sp, color = Av.Muted, lineHeight = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!resolved && !acknowledged && !alert.system) {
                    Spacer(Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        AvButton(t("Acknowledge"), onClick = { onAck(alert.id) }, tone = BtnTone.GHOST, compact = true, height = 27.dp)
                        if (!snoozed) {
                            AvButton(t("Snooze 2 min"), onClick = { onSnooze(alert.id) }, tone = BtnTone.GHOST, compact = true, height = 27.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatePill(text: String, tone: AvTone) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        Modifier
            .height(22.dp)
            .clip(shape)
            .background(tone.soft())
            .border(1.dp, tone.line(), shape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(4.dp).clip(CircleShape).background(tone.color()))
        Spacer(Modifier.width(5.dp))
        Text(text.uppercase(Locale.ITALIAN), style = AvType.button.copy(fontSize = 7.6.sp, letterSpacing = 0.85.sp, color = tone.color()), maxLines = 1)
    }
}

// ---------------------------------------------------------------------------------------------
// Rule editor
// ---------------------------------------------------------------------------------------------

@Composable
private fun RuleEditorCard(
    state: UiState,
    onUpdateRule: (RuleConfig) -> Unit,
    onPreviewRule: (RuleConfig, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rules = state.catalog.rules
    if (rules.isEmpty()) {
        Panel(modifier = modifier, padding = PaddingValues(18.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Kicker(t("RULES UNAVAILABLE"))
                Spacer(Modifier.height(8.dp))
                Text(t("Rules arrive from the Host together with the catalogue."), style = AvType.body)
            }
        }
        return
    }
    var selectedId by rememberSaveable { mutableStateOf("fuel.h2.low") }
    val selectedRule = rules.firstOrNull { it.id == selectedId } ?: rules.first()
    var draft by remember(selectedRule) { mutableStateOf(selectedRule) }
    var menuOpen by remember { mutableStateOf(false) }
    val dirty = draft != selectedRule
    val previewTone = if (!draft.isThreshold && draft.severity == "critical") AvTone.CRIT else AvTone.WARN
    val ctx = ActionContext(state)

    Panel(modifier = modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(t("Selected rule"))
                    Spacer(Modifier.height(2.dp))
                    Box {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .clickable { menuOpen = true }
                                .padding(vertical = 1.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                draft.title.uppercase(Locale.ITALIAN),
                                style = AvType.cardTitle.copy(fontSize = 25.sp, lineHeight = 26.sp, letterSpacing = 1.1.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = t("Choose rule"), tint = Av.Ok, modifier = Modifier.size(22.dp))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            rules.forEach { rule ->
                                DropdownMenuItem(
                                    text = {
                                        Row(Modifier.width(270.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(Modifier.weight(1f)) {
                                                Text(rule.title, style = AvType.cardTitle.copy(fontSize = 17.sp, color = if (rule.id == selectedRule.id) Av.Ok else Av.Text), maxLines = 1)
                                                Text("${familyTitle(rule.family)} · ${rule.id}", style = AvType.mono.copy(fontSize = 7.6.sp, color = Av.Dim), maxLines = 1)
                                            }
                                            if (!rule.enabled) {
                                                Spacer(Modifier.width(6.dp))
                                                Text("OFF", style = AvType.mono.copy(fontSize = 8.sp, color = Av.Dim))
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedId = rule.id
                                        menuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("${selectedRule.id} · v1 · ${familyTitle(selectedRule.family)}", style = AvType.mono.copy(fontSize = 7.8.sp, color = Av.Dim, letterSpacing = 0.25.sp), maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (draft.enabled) t("ENABLED") else "OFF",
                        style = AvType.mono.copy(fontSize = 8.3.sp, color = if (draft.enabled) Av.Ok else Av.Dim, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
                        modifier = Modifier.padding(end = 7.dp),
                    )
                    StarSwitch(
                        checked = draft.enabled,
                        onCheckedChange = { draft = draft.copy(enabled = it) },
                        tone = AvTone.OK,
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            Spacer(Modifier.height(4.dp))

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(draft.description, style = AvType.body.copy(fontSize = 10.2.sp, color = Av.Muted, lineHeight = 14.sp))

                if (draft.isThreshold) {
                    Spacer(Modifier.height(2.dp))
                    ThresholdSlider(
                        label = t("Warning"),
                        value = draft.warningThreshold ?: 0.25f,
                        range = 0f..0.60f,
                        step = 0.01f,
                        tone = Av.Warn,
                        output = "${percentInt(draft.warningThreshold ?: 0.25f)}%",
                        scale = listOf("0%", "30%", "60%"),
                        onChange = { newWarning ->
                            val critical = (draft.criticalThreshold ?: 0.10f).coerceAtMost(newWarning)
                            draft = draft.copy(warningThreshold = newWarning, criticalThreshold = critical)
                        },
                    )
                    ThresholdSlider(
                        label = t("Critical"),
                        value = (draft.criticalThreshold ?: 0.10f).coerceAtMost(draft.warningThreshold ?: 0.25f),
                        range = 0f..0.30f,
                        step = 0.01f,
                        tone = Av.Crit,
                        output = "${percentInt(draft.criticalThreshold ?: 0.10f)}%",
                        scale = listOf("0%", "15%", "30%"),
                        onChange = { newCritical ->
                            val warning = draft.warningThreshold ?: 0.25f
                            draft = draft.copy(criticalThreshold = newCritical.coerceAtMost(warning))
                        },
                    )
                    ThresholdSlider(
                        label = t("Recovery hysteresis"),
                        value = draft.hysteresis ?: 0.05f,
                        range = 0f..0.15f,
                        step = 0.01f,
                        tone = Av.Ok,
                        output = "+${percentInt(draft.hysteresis ?: 0.05f)}%",
                        scale = listOf("0%", "+7.5%", "+15%"),
                        onChange = { draft = draft.copy(hysteresis = it) },
                    )
                } else {
                    Spacer(Modifier.height(7.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x0D8BC7FF))
                            .border(1.dp, Av.InfoLine.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = Av.Info, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            t("Boolean rule: it fires when the described condition is true and the selected context is active. It has no numeric thresholds."),
                            style = AvType.body.copy(fontSize = 9.8.sp, color = Av.Text2, lineHeight = 13.sp),
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
                Spacer(Modifier.height(5.dp))

                // contexts: label on its own line, then the four pills across the full card width
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(t("Context"), style = AvType.cardTitle.copy(fontSize = 17.sp, letterSpacing = 0.8.sp))
                    Text(t("the menu always suspends alarms"), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim), maxLines = 1)
                }
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    ALL_CONTEXTS.split(",").forEach { ctxId ->
                        val on = draft.contexts.contains(ctxId)
                        ContextPill(
                            contextId = ctxId,
                            selected = on,
                            onClick = {
                                val next = if (on) draft.contexts - ctxId else draft.contexts + ctxId
                                draft = draft.copy(contexts = next)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Activation delay"), style = AvType.cardTitle.copy(fontSize = 17.sp, letterSpacing = 0.8.sp))
                        Text(t("The condition must stay true"), style = AvType.mono.copy(fontSize = 7.3.sp, color = Av.Dim), maxLines = 1)
                    }
                    StepperBox(
                        text = formatDelayMs(draft.enterDelayMs),
                        onMinus = { draft = draft.copy(enterDelayMs = (draft.enterDelayMs - 500).coerceAtLeast(0)) },
                        onPlus = { draft = draft.copy(enterDelayMs = (draft.enterDelayMs + 500).coerceAtMost(10_000)) },
                        enabled = draft.enterDelayMs > 0 || true,
                        valueWidth = 62.dp,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Reminder"), style = AvType.cardTitle.copy(fontSize = 17.sp, letterSpacing = 0.8.sp))
                        Text(t("Reminder interval while unacknowledged"), style = AvType.mono.copy(fontSize = 7.3.sp, color = Av.Dim), maxLines = 1)
                    }
                    StepperBox(
                        text = formatReminder(draft.reminderSecs),
                        onMinus = { draft = draft.copy(reminderSecs = (draft.reminderSecs - 30).coerceAtLeast(0)) },
                        onPlus = { draft = draft.copy(reminderSecs = (draft.reminderSecs + 30).coerceAtMost(3_600)) },
                        valueWidth = 62.dp,
                    )
                }

                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
                Spacer(Modifier.height(5.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotifyCell(t("Sound"), "campanello", draft.notify.sound, Modifier.weight(1f)) {
                            draft = draft.copy(notify = draft.notify.copy(sound = it))
                        }
                        NotifyCell(t("Vibration"), "impulso", draft.notify.vibration, Modifier.weight(1f)) {
                            draft = draft.copy(notify = draft.notify.copy(vibration = it))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotifyCell(t("TTS voice"), t("voice synthesis"), draft.notify.tts, Modifier.weight(1f)) {
                            draft = draft.copy(notify = draft.notify.copy(tts = it))
                        }
                        NotifyCell(t("Repeat audio"), t("only if unacknowledged"), draft.notify.repeatAudio, Modifier.weight(1f)) {
                            draft = draft.copy(notify = draft.notify.copy(repeatAudio = it))
                        }
                    }
                }

                Spacer(Modifier.height(5.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .background(Brush.horizontalGradient(listOf(previewTone.color().copy(alpha = 0.13f), previewTone.color().copy(alpha = 0.03f))))
                        .border(1.dp, previewTone.line().copy(alpha = 0.65f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Warning, contentDescription = null, tint = previewTone.color(), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (draft.isThreshold) t("%s · WARNING", ruleSampleTitle(draft)) else ruleSampleTitle(draft),
                        style = AvType.cardTitle.copy(fontSize = 18.sp, letterSpacing = 0.9.sp, color = if (previewTone == AvTone.CRIT) Av.CritText else Av.WarnText),
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(t("Local preview"), style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim), maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
            }

            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                AvButton(
                    text = t("Test"),
                    onClick = { onPreviewRule(draft, ruleSampleTitle(draft)) },
                    tone = BtnTone.GHOST,
                    height = 33.dp,
                    compact = true,
                )
                AvButton(
                    text = t("Cancel"),
                    onClick = { draft = selectedRule },
                    tone = BtnTone.DIM,
                    height = 33.dp,
                    compact = true,
                    enabled = dirty,
                )
                Spacer(Modifier.weight(1f))
                AvButton(
                    text = t("Save"),
                    onClick = { onUpdateRule(draft) },
                    tone = BtnTone.PRIMARY,
                    height = 33.dp,
                    compact = true,
                    enabled = dirty && !state.offline && !ctx.offline,
                )
            }
        }
    }
}

@Composable
private fun ThresholdSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    tone: Color,
    output: String,
    scale: List<String>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = AvType.cardTitle.copy(fontSize = 18.sp, letterSpacing = 0.8.sp))
            Text(output, style = AvType.mono.copy(fontSize = 10.5.sp, color = tone, fontWeight = FontWeight.Medium))
        }
        AvSlider(
            value = value,
            valueRange = range,
            step = step,
            tone = tone,
            onChange = onChange,
            modifier = Modifier.fillMaxWidth().height(22.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 0.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            scale.forEach { Text(it, style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, lineHeight = 8.sp)) }
        }
    }
}

@Composable
private fun ContextPill(contextId: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier
            .height(27.dp)
            .clip(shape)
            .background(if (selected) Av.OkSoft else Color(0x0AFFFFFF))
            .border(1.dp, if (selected) Av.OkLine else Av.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            contextTitle(contextId).uppercase(Locale.ITALIAN),
            style = AvType.button.copy(fontSize = 7.8.sp, letterSpacing = 0.75.sp, color = if (selected) Av.Ok else Av.Dim),
            maxLines = 1,
        )
    }
}

@Composable
private fun NotifyCell(title: String, sub: String, checked: Boolean, modifier: Modifier = Modifier, onToggle: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier
            .height(42.dp)
            .clip(shape)
            .background(Color(0x08FFFFFF))
            .border(1.dp, Av.Line, shape)
            .padding(start = 9.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(Locale.ITALIAN), style = AvType.button.copy(fontSize = 8.3.sp, letterSpacing = 0.95.sp, color = Av.Text2), maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(sub, style = AvType.mono.copy(fontSize = 7.2.sp, color = Av.Dim, lineHeight = 8.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(4.dp))
        StarSwitch(checked = checked, onCheckedChange = onToggle, tone = AvTone.OK)
    }
}
