package gg.starpanels.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gg.starpanels.app.data.parseInviteUrl
import gg.starpanels.app.service.MonitorService
import gg.starpanels.app.ui.components.AtmosphereOverlay
import gg.starpanels.app.ui.components.AvionicsBackground
import gg.starpanels.app.ui.screens.MainShell
import gg.starpanels.app.ui.screens.PairingScreen
import gg.starpanels.app.ui.theme.StarPanelsTheme

class MainActivity : ComponentActivity() {
    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as StarPanelsApp).container
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        handleInviteIntent(intent)

        setContent {
            StarPanelsTheme {
                val state by container.repository.state.collectAsStateWithLifecycle()
                val muted by container.notifier.muted.collectAsStateWithLifecycle()
                val context = LocalContext.current

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val hasServer = state.server != null
                LaunchedEffect(hasServer) {
                    if (hasServer) {
                        ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
                    } else {
                        context.stopService(Intent(context, MonitorService::class.java))
                    }
                }
                LaunchedEffect(Unit) {
                    if (hasServer) container.repository.ensureConnected()
                }

                AvionicsBackground {
                    AtmosphereOverlay(Modifier.matchParentSize())
                    Box(
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .imePadding()
                    ) {
                        val server = state.server
                        if (server == null) {
                            PairingScreen(
                                pairing = state.pairing,
                                pairError = state.pairError,
                                demoHint = state.demo,
                                onInvite = { container.repository.submitInvite(it) },
                            )
                        } else {
                            MainShell(
                                state = state,
                                muted = muted,
                                repository = container.repository,
                                notifier = container.notifier,
                                onToggleMute = { container.notifier.setMuted(!muted) },
                                onUnpair = { container.repository.forgetServer() },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleInviteIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun handleInviteIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (!data.scheme.equals("starpanels", ignoreCase = true)) return
        val invite = parseInviteUrl(data.toString())
        if (invite != null) {
            container.repository.submitInvite(invite)
        }
        // Consume the deep link so a configuration change or process restore does not re-pair.
        intent.data = null
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
