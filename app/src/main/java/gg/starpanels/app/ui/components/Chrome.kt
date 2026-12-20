package gg.starpanels.app.ui.components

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import gg.starpanels.app.data.Alert
import gg.starpanels.app.data.Snapshot
import gg.starpanels.app.data.UiState
import gg.starpanels.app.ui.ActionContext
import gg.starpanels.app.ui.contextLabel
import gg.starpanels.app.ui.masterModeLabel
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import gg.starpanels.app.ui.theme.BarlowFamily
import gg.starpanels.app.ui.theme.MonoFamily
import gg.starpanels.app.ui.timeHm

enum class MainTab(val label: String, val icon: ImageVector) {
    FLIGHT(t("Flight"), Icons.Outlined.Explore),
    MFD(t("MFD"), Icons.Outlined.Dashboard),
    SYSTEMS(t("Systems"), Icons.Outlined.Layers),
    WEAPONS(t("Weapons"), Icons.Outlined.GpsFixed),
    QUANTUM("Quantum", Icons.Outlined.Public),
    UTILITY(t("Utility"), Icons.Outlined.GridView),
    LOG("Log", Icons.Outlined.Notifications),
}

data class TopStatus(val label: String, val tone: AvTone)

fun topStatus(state: UiState): TopStatus {
    val snap = state.snapshot
    return when {
        state.offline && state.connected -> TopStatus(t("LINK LOST"), AvTone.CRIT)
        state.offline && snap == null -> TopStatus(t("CONNECTING…"), AvTone.WARN)
        state.offline -> TopStatus(t("LINK LOST"), AvTone.CRIT)
        snap == null -> TopStatus(t("CONNECTING…"), AvTone.WARN)
        snap.link.demo -> TopStatus("DEMO · 10 Hz", AvTone.OK)
        snap.link.stale && !snap.link.gameConnected -> TopStatus(t("NOT CONNECTED"), AvTone.WARN)
        snap.link.stale -> TopStatus(t("WAITING"), AvTone.WARN)
        else -> TopStatus(t("LIVE · %d ms", snap.link.frameAgeMs.coerceAtLeast(1)), AvTone.OK)
    }
}

@Composable
fun TopBar(
    state: UiState,
    muted: Boolean,
    onBell: () -> Unit,
    onToggleMute: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = state.snapshot
    val status = topStatus(state)
    val now = System.currentTimeMillis()
    val activeCount = snap?.alerts?.active?.count { it.snoozedUntilMs == null || it.snoozedUntilMs <= now } ?: 0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(Brush.verticalGradient(listOf(Color(0xEB090F11), Color(0xB8080D0F))))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.width(218.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(size = 30.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "STARPANELS",
                    style = AvType.cardTitle.copy(fontSize = 19.sp, letterSpacing = 2.4.sp, color = Av.Text),
                    maxLines = 1,
                )
                Text(
                    "FLIGHT CONSOLE",
                    style = AvType.mono.copy(fontSize = 6.8.sp, letterSpacing = 1.75.sp, color = Av.Dim, lineHeight = 8.sp),
                    maxLines = 1,
                )
            }
        }
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // status pill
            val shape = RoundedCornerShape(2.dp)
            Row(
                Modifier
                    .height(26.dp)
                    .clip(shape)
                    .background(status.tone.soft())
                    .border(1.dp, status.tone.line(), shape)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(status.tone.color()))
                Spacer(Modifier.width(7.dp))
                Text(
                    status.label,
                    style = AvType.mono.copy(fontSize = 9.3.sp, letterSpacing = 0.8.sp, color = status.tone.color(), fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
            }
            Box(Modifier.width(1.dp).height(20.dp).background(Av.Line))
            Text(
                snap?.ship?.name ?: t("NO CONNECTION"),
                style = AvType.cardTitle.copy(fontSize = 17.5.sp, letterSpacing = 1.1.sp, color = if (state.offline) Av.Muted else Av.Text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            val mode = snap?.ship?.masterMode?.mode
            if (mode != null) {
                Chip(masterModeLabel(mode), tone = AvTone.OK, dot = true)
            }
            Chip(contextLabel(snap), tone = AvTone.NEUTRAL)
            if (state.readOnly) Chip(t("Read only"), tone = AvTone.WARN)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                timeHm(snap?.tsMs ?: now),
                style = AvType.mono.copy(fontSize = 12.5.sp, color = Av.Text2, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
            )
            Spacer(Modifier.width(2.dp))
            IconBadge(
                icon = Icons.Outlined.Notifications,
                contentDescription = t("Alarm centre"),
                onClick = onBell,
                badge = activeCount,
            )
            IconBadge(
                icon = if (muted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                contentDescription = if (muted) t("Re-enable alarm audio") else t("Mute alarm audio"),
                onClick = onToggleMute,
                tint = if (muted) Av.Warn else Av.Text2,
                highlighted = muted,
            )
            IconBadge(icon = Icons.Outlined.Tune, contentDescription = t("Settings"), onClick = onSettings)
        }
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
    tint: Color = Av.Text2,
    highlighted: Boolean = false,
) {
    val shape = RoundedCornerShape(2.dp)
    Box(modifier.size(33.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(if (highlighted) Av.WarnSoft else Color(0x66080D0F))
                .border(1.dp, if (highlighted) Av.WarnLine else Av.Line, shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(17.dp))
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .height(17.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Av.Crit)
                    .border(2.dp, Color(0xFF080D0F), RoundedCornerShape(9.dp))
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (badge > 99) "99+" else badge.toString(),
                    style = AvType.mono.copy(fontSize = 8.5.sp, color = Av.CritInk, fontWeight = FontWeight.Medium, lineHeight = 9.sp),
                )
            }
        }
    }
}

@Composable
fun NavRail(
    current: MainTab,
    onSelect: (MainTab) -> Unit,
    alertCount: Int,
    frameAgeMs: Long?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(62.dp)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(Color(0x94080D0F), Color(0x61070B0D))))
            .border(1.dp, Av.Line)
            .padding(top = 6.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MainTab.entries.forEach { tab ->
            val active = tab == current
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(55.dp)
                    .clickable { onSelect(tab) }
                    .background(
                        if (active) Brush.horizontalGradient(listOf(Color(0x1F7FE7D0), Color.Transparent))
                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
            ) {
                if (active) {
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .width(3.dp)
                            .height(30.dp)
                            .background(Av.Ok)
                    )
                }
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Icon(
                            tab.icon,
                            contentDescription = tab.label,
                            tint = if (active) Av.Ok else Av.Dim,
                            modifier = Modifier.size(20.dp),
                        )
                        if (tab == MainTab.LOG && alertCount > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 9.dp, y = (-7).dp)
                                    .height(15.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Av.Crit)
                                    .padding(horizontal = 3.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (alertCount > 9) "9+" else alertCount.toString(),
                                    style = AvType.mono.copy(fontSize = 7.5.sp, color = Av.CritInk, fontWeight = FontWeight.Medium, lineHeight = 8.sp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        tab.label.uppercase(),
                        style = AvType.button.copy(
                            fontSize = 7.6.sp,
                            letterSpacing = 0.9.sp,
                            color = if (active) Av.Text else Av.Dim,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(5, 8, 11, 14, 10).forEachIndexed { index, h ->
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .background(if (index < 4) Av.Ok.copy(alpha = if (index == 3) 0.8f else 0.45f) else Av.Ok.copy(alpha = 0.2f))
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text("10 Hz", style = AvType.mono.copy(fontSize = 7.5.sp, color = Av.Muted, lineHeight = 9.sp, fontWeight = FontWeight.Medium))
            Text("stream", style = AvType.mono.copy(fontSize = 6.8.sp, color = Av.Dim, lineHeight = 8.sp))
            Spacer(Modifier.height(3.dp))
            Text(t("data age"), style = AvType.mono.copy(fontSize = 6.8.sp, color = Av.Dim, lineHeight = 8.sp))
            Text(
                frameAgeMs?.let { "${it.coerceAtLeast(1)} ms" } ?: "—",
                style = AvType.mono.copy(fontSize = 7.5.sp, color = Av.Muted, lineHeight = 9.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

/**
 * Non-blocking alert stack under the top bar. Host alerts come already sorted (critical first) and
 * carry their own acknowledgement state; local transport problems are shown here too.
 */
@Composable
fun AlertBanners(
    state: UiState,
    onAck: (String) -> Unit,
    onCommand: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = state.snapshot
    Column(modifier.fillMaxWidth()) {
        if (state.offline) {
            LocalBanner(
                title = if (!state.connected && snap == null) t("CONNECTING TO HOST…") else t("PC CONNECTION LOST"),
                detail = if (!state.connected && snap == null) t("Waiting to connect to the Host") else t("Data not updated · reconnecting"),
                tone = AvTone.WARN,
            )
            return@Column
        }
        if (snap == null) {
            LocalBanner(
                title = t("CONNECTING TO HOST…"),
                detail = t("Waiting for the first data from the Host"),
                tone = AvTone.WARN,
            )
            return@Column
        }
        val now = System.currentTimeMillis()
        val visible = snap.alerts.active.filter { it.snoozedUntilMs == null || it.snoozedUntilMs <= now }
        val ctx = ActionContext(state)
        visible.take(2).forEachIndexed { index, alert ->
            val extra = if (index == 1 && visible.size > 2) visible.size - 2 else 0
            AlertBannerRow(
                alert = alert,
                extraCount = extra,
                ctx = ctx,
                onAck = { onAck(alert.id) },
                onCommand = onCommand,
            )
        }
    }
}

@Composable
private fun LocalBanner(title: String, detail: String, tone: AvTone) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(43.dp)
            .background(Brush.horizontalGradient(listOf(tone.color().copy(alpha = 0.16f), tone.color().copy(alpha = 0.03f), Color(0x0A0C1214))))
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(tone.color()))
        Spacer(Modifier.width(12.dp))
        Icon(Icons.Outlined.Info, contentDescription = null, tint = tone.color(), modifier = Modifier.size(19.dp).align(Alignment.CenterVertically))
        Spacer(Modifier.width(10.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AvType.cardTitle.copy(fontSize = 19.sp, letterSpacing = 1.0.sp, color = tone.color()), maxLines = 1)
            Spacer(Modifier.width(12.dp))
            Text(detail, style = AvType.body.copy(color = tone.color().copy(alpha = 0.72f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
}

@Composable
private fun AlertBannerRow(
    alert: Alert,
    extraCount: Int,
    ctx: ActionContext,
    onAck: () -> Unit,
    onCommand: (String, Int?) -> Unit,
) {
    val tone = severityTone(alert.severity)
    val titleColor = when (tone) {
        AvTone.CRIT -> Av.CritText
        AvTone.WARN -> Av.WarnText
        else -> Av.Text
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        tone.color().copy(alpha = 0.22f),
                        tone.color().copy(alpha = 0.07f),
                        Color(0x730C1214),
                    )
                )
            )
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(tone.color()))
        Spacer(Modifier.width(12.dp))
        Icon(
            if (tone == AvTone.INFO) Icons.Outlined.Info else Icons.Outlined.Warning,
            contentDescription = null,
            tint = tone.color(),
            modifier = Modifier.size(20.dp).align(Alignment.CenterVertically),
        )
        Spacer(Modifier.width(10.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                alert.title,
                style = AvType.cardTitle.copy(fontSize = 20.sp, letterSpacing = 1.05.sp, color = titleColor),
                maxLines = 1,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                alert.detail,
                style = AvType.body.copy(fontSize = 10.5.sp, color = tone.color().copy(alpha = 0.78f), lineHeight = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (extraCount > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    t("+%d in the log", extraCount),
                    style = AvType.mono.copy(fontSize = 8.5.sp, color = Av.Muted),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (alert.status == "active") {
                AvButton("ACK", onClick = onAck, tone = BtnTone.GHOST, compact = true, height = 29.dp)
            } else {
                Chip(t("Acknowledged"), tone = AvTone.NEUTRAL, dot = true)
            }
            if (alert.ruleId == "shield.disabled") {
                val action = "v_power_set_shields_on"
                val pending = ctx.pending(action)
                AvButton(
                    text = if (pending) t("Sending…") else t("Re-arm shields"),
                    onClick = { onCommand(action, null) },
                    tone = BtnTone.CRIT,
                    compact = true,
                    height = 29.dp,
                    enabled = ctx.enabled(action),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
}

@Composable
fun SettingsDialog(
    state: UiState,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onDismiss: () -> Unit,
    onUnpair: () -> Unit,
) {
    var confirmUnpair by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Panel(modifier = Modifier.width(450.dp), padding = PaddingValues(18.dp)) {
            Column(Modifier.fillMaxWidth()) {
                Eyebrow(t("Settings"))
                Spacer(Modifier.height(5.dp))
                Text("StarPanels", style = AvType.cardTitle.copy(fontSize = 28.sp, letterSpacing = 1.8.sp))
                Spacer(Modifier.height(10.dp))
                Hairline()
                Spacer(Modifier.height(10.dp))
                InfoRow("Host", state.hostName ?: state.server?.hostName ?: "—")
                InfoRow(t("Address"), state.server?.let { "${it.host}:${it.port}" } ?: "—")
                InfoRow(t("Mode"), if (state.demo) t("Demo (simulated data)") else "Live (Star Citizen)")
                InfoRow(t("Permissions"), if (state.readOnly) t("Read only") else t("Read and allowlisted commands"))
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Alarm audio"), style = AvType.rowTitle.copy(fontSize = 19.sp))
                        Spacer(Modifier.height(3.dp))
                        Text(
                            t("Sound, vibration and voice. Alarms always stay visible on screen."),
                            style = AvType.body.copy(fontSize = 10.sp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    StarSwitch(checked = !muted, onCheckedChange = { onToggleMute() }, tone = AvTone.OK)
                }
                Spacer(Modifier.height(12.dp))
                Hairline()
                Spacer(Modifier.height(12.dp))
                if (confirmUnpair) {
                    Text(
                        t("The tablet will forget the pairing and the Host will need a new QR code. Continue?"),
                        style = AvType.body.copy(color = Av.Warn, fontSize = 11.sp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvButton(t("Cancel"), onClick = { confirmUnpair = false }, modifier = Modifier.weight(1f), tone = BtnTone.GHOST)
                        AvButton(t("Disconnect"), onClick = { onUnpair(); onDismiss() }, modifier = Modifier.weight(1f), tone = BtnTone.CRIT)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvButton(
                            t("Disconnect tablet"),
                            onClick = { confirmUnpair = true },
                            modifier = Modifier.weight(1f),
                            tone = BtnTone.CRIT_OUTLINE,
                            leading = Icons.Outlined.Lock,
                        )
                        AvButton(t("Close"), onClick = onDismiss, modifier = Modifier.weight(1f), tone = BtnTone.PRIMARY)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label.uppercase(), style = AvType.eyebrow.copy(fontSize = 8.8.sp))
        Text(value, style = AvType.mono.copy(fontSize = 9.5.sp, color = Av.Text2, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}
