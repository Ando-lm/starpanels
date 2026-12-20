package gg.starpanels.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gg.starpanels.app.alerts.AlertNotifier
import gg.starpanels.app.data.StarPanelsRepository
import gg.starpanels.app.data.UiState
import gg.starpanels.app.data.UiToast
import gg.starpanels.app.data.UiToastTone
import gg.starpanels.app.ui.components.AlertBanners
import gg.starpanels.app.ui.components.AtmosphereOverlay
import gg.starpanels.app.ui.components.AvionicsBackground
import gg.starpanels.app.ui.components.MainTab
import gg.starpanels.app.ui.components.NavRail
import gg.starpanels.app.ui.components.SettingsDialog
import gg.starpanels.app.ui.components.TopBar
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import kotlinx.coroutines.delay

@Composable
fun MainShell(
    state: UiState,
    muted: Boolean,
    repository: StarPanelsRepository,
    notifier: AlertNotifier,
    onToggleMute: () -> Unit,
    onUnpair: () -> Unit,
) {
    var tabName by rememberSaveable { mutableStateOf(MainTab.FLIGHT.name) }
    val tab = remember(tabName) { MainTab.valueOf(tabName) }
    var showSettings by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<UiToast?>(null) }

    LaunchedEffect(repository) {
        repository.toasts.collect { toast = it }
    }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(3_800)
            toast = null
        }
    }

    val snap = state.snapshot
    val now = System.currentTimeMillis()
    val alertCount = snap?.alerts?.active?.count { it.snoozedUntilMs == null || it.snoozedUntilMs <= now } ?: 0
    val onCommand: (String, Int?) -> Unit = { action, hold -> repository.sendCommand(action, hold); Unit }

    AvionicsBackground {
        AtmosphereOverlay(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize()) {
            TopBar(
                state = state,
                muted = muted,
                onBell = { tabName = MainTab.LOG.name },
                onToggleMute = onToggleMute,
                onSettings = { showSettings = true },
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Av.Line))
            // On the alert centre the log itself is the alert surface, so the global banners are hidden
            // there and the page gets the full height for the ledger and the rule editor.
            if (tab != MainTab.LOG) {
                AlertBanners(
                    state = state,
                    onAck = { repository.ack(it) },
                    onCommand = onCommand,
                )
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                NavRail(
                    current = tab,
                    onSelect = { tabName = it.name },
                    alertCount = alertCount,
                    frameAgeMs = snap?.link?.frameAgeMs,
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 11.dp, vertical = 9.dp)
                ) {
                    when (tab) {
                        MainTab.FLIGHT -> FlightScreen(state = state, onCommand = onCommand, modifier = Modifier.fillMaxSize())
                        MainTab.MFD -> MfdScreen(state = state, onCommand = onCommand, modifier = Modifier.fillMaxSize())
                        MainTab.SYSTEMS -> SystemsScreen(state = state, onCommand = onCommand, modifier = Modifier.fillMaxSize())
                        MainTab.WEAPONS -> WeaponsScreen(state = state, onCommand = onCommand, modifier = Modifier.fillMaxSize())
                        MainTab.QUANTUM -> QuantumScreen(state = state, onCommand = onCommand, modifier = Modifier.fillMaxSize())
                        MainTab.UTILITY -> UtilityScreen(state = state, onCommand = onCommand, modifier = Modifier.fillMaxSize())
                        MainTab.LOG -> LogScreen(
                            state = state,
                            onAck = { repository.ack(it) },
                            onSnooze = { repository.snooze(it, 2) },
                            onUpdateRule = { repository.updateRule(it) },
                            onPreviewRule = { rule, title -> notifier.preview(rule, title) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (showSettings) {
            SettingsDialog(
                state = state,
                muted = muted,
                onToggleMute = onToggleMute,
                onDismiss = { showSettings = false },
                onUnpair = onUnpair,
            )
        }

        val currentToast = toast
        if (currentToast != null) {
            val tone = when (currentToast.tone) {
                UiToastTone.CRIT -> Av.Crit
                UiToastTone.WARN -> Av.Warn
                UiToastTone.INFO -> Av.Ok
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .widthIn(max = 640.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xF0101B1F))
                    .border(1.dp, tone.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            ) {
                Text(currentToast.message, style = AvType.body.copy(fontSize = 11.5.sp, color = Av.Text, lineHeight = 15.sp))
            }
        }
    }
}
