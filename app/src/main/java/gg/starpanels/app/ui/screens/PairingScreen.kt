package gg.starpanels.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import gg.starpanels.app.data.Invite
import gg.starpanels.app.data.parseInviteUrl
import gg.starpanels.app.ui.components.AtmosphereOverlay
import gg.starpanels.app.ui.components.AvButton
import gg.starpanels.app.ui.components.AvTone
import gg.starpanels.app.ui.components.AvionicsBackground
import gg.starpanels.app.ui.components.BtnTone
import gg.starpanels.app.ui.components.Chip
import gg.starpanels.app.ui.components.Logo
import gg.starpanels.app.ui.components.Panel
import gg.starpanels.app.ui.theme.Av
import gg.starpanels.app.ui.theme.AvType
import gg.starpanels.app.ui.theme.BarlowFamily
import gg.starpanels.app.ui.theme.MonoFamily

@Composable
fun PairingScreen(
    pairing: Boolean,
    pairError: String?,
    demoHint: Boolean,
    onInvite: (Invite) -> Unit,
) {
    val context = LocalContext.current
    var link by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val parsed = remember(link) { parseInviteUrl(link) }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents
        if (!raw.isNullOrBlank()) {
            val invite = parseInviteUrl(raw)
            if (invite != null) {
                localError = null
                link = raw
                onInvite(invite)
            } else {
                localError = "Il QR non contiene un invito StarPanels valido. Usa il QR generato dal pannello admin dell'Host."
            }
        }
    }

    fun launchScan() {
        if (pairing) return
        localError = null
        val options = ScanOptions()
            .setOrientationLocked(true)
            .setPrompt("Inquadra il QR mostrato dall'Host")
            .setBeepEnabled(false)
        try {
            scanLauncher.launch(options)
        } catch (_: Exception) {
            localError = "Fotocamera non disponibile: incolla il link di abbinamento qui sotto."
        }
    }

    fun pasteFromClipboard() {
        if (pairing) return
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
            if (text.isNullOrBlank()) {
                localError = "Gli appunti sono vuoti: copia il link di abbinamento dall'Host."
            } else {
                link = text.trim()
                localError = null
            }
        } catch (_: Exception) {
            localError = "Impossibile leggere gli appunti."
        }
    }

    Box(Modifier.fillMaxSize()) {
        AtmosphereOverlay(Modifier.matchParentSize())
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            // ---- left: identity + what the app does ----
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Logo(size = 50.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            "STARPANELS",
                            style = AvType.cardTitle.copy(fontSize = 44.sp, letterSpacing = 4.4.sp, lineHeight = 44.sp),
                        )
                        Text(
                            "CONSOLE DI VOLO PER STAR CITIZEN",
                            style = AvType.mono.copy(fontSize = 8.5.sp, letterSpacing = 2.0.sp, color = AvType.eyebrow.color, lineHeight = 12.sp),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "La tua strumentazione di volo, sul tablet.",
                    style = AvType.cardTitle.copy(
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        letterSpacing = 0.4.sp,
                        color = Av.Text,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Telemetria reale dal gioco, allarmi che non si perdono e comandi allowlisted con conferma dello stato. " +
                        "Tutto passa dalla rete locale: nessun account, nessun cloud.",
                    style = AvType.body.copy(fontSize = 12.sp, lineHeight = 18.sp, color = Av.Text2),
                    modifier = Modifier.width(490.dp),
                )
                Spacer(Modifier.height(22.dp))
                FeatureRow(Icons.Outlined.Explore, "Telemetria live", "Volo, scudi, carburante, quantum, armi e sistemi letti dalla nave.")
                FeatureRow(Icons.Outlined.Notifications, "Allarmi intelligenti", "Scudi disabilitati, carburante basso, missile in arrivo: soglie, isteresi e promemoria.")
                FeatureRow(Icons.Outlined.Lock, "Solo comandi allowlisted", "Nessuna macro e nessuna azione automatica: ogni comando parte da un tuo tocco.")
                FeatureRow(Icons.Outlined.Wifi, "Solo rete locale", "Host sul PC e tablet sulla stessa Wi-Fi. La passphrase del gioco resta sull'Host.")
            }

            // ---- right: pairing card ----
            Panel(
                modifier = Modifier.width(430.dp).fillMaxHeight(),
                padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Abbina il tablet", style = AvType.cardTitle.copy(fontSize = 27.sp, letterSpacing = 1.8.sp))
                        Chip(
                            text = when {
                                parsed == null -> "TLS + pinning"
                                parsed.demo -> "Demo"
                                else -> "Live"
                            },
                            tone = if (parsed?.demo == true) AvTone.OK else AvTone.NEUTRAL,
                            dot = true,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Apri il pannello admin dell'Host sul PC (http://127.0.0.1:4780) e inquadra il QR con questo tablet. " +
                            "In alternativa incolla qui il link di abbinamento.",
                        style = AvType.body.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    )
                    Spacer(Modifier.height(14.dp))
                    AvButton(
                        text = "Scansiona il QR dell'Host",
                        onClick = { launchScan() },
                        modifier = Modifier.fillMaxWidth(),
                        tone = BtnTone.PRIMARY,
                        height = 46.dp,
                        enabled = !pairing,
                        leading = Icons.Outlined.CameraAlt,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(1.dp).background(Av.Line))
                        Text("oppure incolla il link", style = AvType.mono.copy(fontSize = 8.5.sp, color = Av.Dim), modifier = Modifier.padding(horizontal = 10.dp))
                        Box(Modifier.weight(1f).height(1.dp).background(Av.Line))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("LINK DI ABBINAMENTO", style = AvType.eyebrow)
                    Spacer(Modifier.height(6.dp))
                    val fieldShape = RoundedCornerShape(2.dp)
                    BasicTextField(
                        value = link,
                        onValueChange = {
                            link = it
                            localError = null
                        },
                        enabled = !pairing,
                        singleLine = true,
                        textStyle = AvType.mono.copy(fontSize = 10.5.sp, color = Av.Text),
                        cursorBrush = SolidColor(Av.Ok),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(fieldShape)
                            .background(Color(0x66000000))
                            .border(1.dp, if (parsed != null) Av.OkLine else Av.Line, fieldShape)
                            .padding(horizontal = 12.dp),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                if (link.isEmpty()) {
                                    Text(
                                        "starpanels://pair?host=…&port=4747&fp=…&code=…",
                                        style = AvType.mono.copy(fontSize = 10.sp, color = Av.Dim),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvButton(
                            "Incolla",
                            onClick = { pasteFromClipboard() },
                            modifier = Modifier.weight(1f),
                            tone = BtnTone.GHOST,
                            height = 36.dp,
                            enabled = !pairing,
                            leading = Icons.Outlined.ContentPaste,
                        )
                        AvButton(
                            "Associa",
                            onClick = {
                                parsed?.let {
                                    localError = null
                                    onInvite(it)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            tone = BtnTone.PRIMARY,
                            height = 36.dp,
                            enabled = parsed != null && !pairing,
                            leading = Icons.Outlined.Link,
                        )
                    }
                    if (parsed != null && !pairing) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Host ${parsed.host}:${parsed.port} · impronta TLS ${parsed.fingerprint.take(12)}… · codice ${parsed.pairingCode}",
                            style = AvType.mono.copy(fontSize = 8.6.sp, color = Av.Muted),
                            maxLines = 2,
                        )
                    }
                    if (pairing) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(2.dp))
                                .background(Av.OkSoft)
                                .border(1.dp, Av.OkLine, RoundedCornerShape(2.dp))
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(color = Av.Ok, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Abbinamento in corso… tieni il tablet sulla stessa rete dell'Host.",
                                style = AvType.body.copy(fontSize = 10.5.sp, color = Av.Ok),
                            )
                        }
                    }
                    val error = localError ?: pairError
                    if (error != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(2.dp))
                                .background(Av.CritSoft)
                                .border(1.dp, Av.CritLine, RoundedCornerShape(2.dp))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Outlined.Warning, contentDescription = null, tint = Av.Crit, modifier = Modifier.size(17.dp).padding(top = 1.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(error, style = AvType.body.copy(fontSize = 10.5.sp, color = Av.CritText, lineHeight = 14.sp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Suggerimento: se il QR non si collega, controlla che l'Host sia avviato, che il tablet sia sulla stessa Wi-Fi " +
                            "e che l'indirizzo nel QR corrisponda all'IP LAN del PC.",
                        style = AvType.body.copy(fontSize = 9.5.sp, color = Av.Dim, lineHeight = 13.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Av.OkSoft)
                .border(1.dp, Av.OkLine, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Av.Ok, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.width(448.dp)) {
            Text(title, style = AvType.rowTitle.copy(fontSize = 19.sp, letterSpacing = 0.9.sp))
            Spacer(Modifier.height(1.dp))
            Text(detail, style = AvType.body.copy(fontSize = 10.3.sp, color = Av.Muted, lineHeight = 13.sp), maxLines = 2)
        }
    }
}
