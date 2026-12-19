package gg.starpanels.app.data

import android.content.Context
import android.os.Build
import android.os.SystemClock
import gg.starpanels.app.alerts.AlertNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

enum class UiToastTone { INFO, WARN, CRIT }

data class UiToast(val message: String, val tone: UiToastTone = UiToastTone.INFO)

data class UiState(
    /** Non-null once paired: the main console is shown, even while the socket is reconnecting. */
    val server: PairedServer? = null,
    /** A fresh QR/code pairing attempt is in flight. */
    val pairing: Boolean = false,
    /** Welcome received on the current socket. */
    val connected: Boolean = false,
    /** Socket was connected but snapshots stopped arriving (or the socket dropped and is retrying). */
    val localLinkLost: Boolean = false,
    val pairError: String? = null,
    val hostName: String? = null,
    val demo: Boolean = false,
    val readOnly: Boolean = false,
    val catalog: Catalog = Catalog(),
    val snapshot: Snapshot? = null,
    /** action name -> request id while a command waits for its commandResult. */
    val pendingActions: Map<String, String> = emptyMap(),
) {
    val offline: Boolean get() = server != null && (!connected || localLinkLost)
}

/**
 * Owns the single WSS connection to the Host, the persisted pairing token, reconnection and the
 * host-driven catalog/snapshot flow. It never evaluates alerts itself: the Host is the source of
 * truth and pushes alerts inside each snapshot.
 */
class StarPanelsRepository(
    context: Context,
    private val notifier: AlertNotifier,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("starpanels_session", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _toasts = MutableSharedFlow<UiToast>(extraBufferCapacity = 32)
    val toasts: SharedFlow<UiToast> = _toasts.asSharedFlow()

    private val connSeq = AtomicLong(0)
    private val requestSeq = AtomicLong(0)
    @Volatile private var activeConn: Long = 0
    @Volatile private var socket: WebSocket? = null
    @Volatile private var saved: PairedServer? = null
    @Volatile private var pairingInvite: Invite? = null
    @Volatile private var connectingAsPairing: Boolean = false
    @Volatile private var handshakeAuthError: String? = null
    @Volatile private var lastSnapshotAt: Long = 0
    @Volatile private var started: Boolean = false
    private var reconnectJob: Job? = null
    private var watchdogJob: Job? = null
    private var reconnectAttempt = 0
    private var wsClient: OkHttpClient? = null

    /** Loads the saved pairing and starts connecting. Safe to call from Application and Service. */
    @Synchronized
    fun start() {
        if (started) return
        started = true
        val profile = loadSaved()
        if (profile != null) {
            saved = profile
            _state.value = UiState(
                server = profile,
                connected = false,
                localLinkLost = true,
                hostName = profile.hostName,
                demo = profile.demo,
                pairing = false,
            )
            connectSaved()
        }
    }

    /** Called by the foreground service; reconnects if the socket is down and a server is saved. */
    fun ensureConnected() {
        if (saved != null && activeConn == 0L && !connectingAsPairing) {
            reconnectJob?.cancel()
            connectSaved()
        }
    }

    /** Starts a fresh pairing attempt from a scanned/pasted/deep-linked invite. */
    @Synchronized
    fun submitInvite(invite: Invite) {
        cancelJobs()
        activeConn = 0
        socket?.close(1000, "new pairing")
        socket = null
        saved = null
        saveSaved(null)
        handshakeAuthError = null
        pairingInvite = invite
        connectingAsPairing = true
        reconnectAttempt = 0
        _state.value = UiState(
            server = null,
            pairing = true,
            connected = false,
            localLinkLost = false,
            pairError = null,
            hostName = "StarPanels Host",
            demo = invite.demo,
        )
        openSocket(
            host = invite.host,
            port = invite.port,
            fingerprint = invite.fingerprint,
            token = null,
            pairing = invite,
        )
    }

    /** Forgets the pairing and closes the socket. The UI returns to the pairing screen. */
    @Synchronized
    fun forgetServer() {
        cancelJobs()
        activeConn = 0
        socket?.close(1000, "unpaired")
        socket = null
        saved = null
        saveSaved(null)
        pairingInvite = null
        connectingAsPairing = false
        handshakeAuthError = null
        _state.value = UiState()
        _toasts.tryEmit(UiToast("Tablet disaccoppiato dall'Host", UiToastTone.INFO))
    }

    /** Sends one allowlisted action after an explicit tap. Returns the request id, or null. */
    fun sendCommand(action: String, holdMs: Int? = null): String? {
        val st = _state.value
        if (st.readOnly) {
            toast("Host in modalità solo lettura: comando non inviato", UiToastTone.WARN)
            return null
        }
        if (!st.connected || st.localLinkLost) {
            toast("Host non collegato: comando non inviato", UiToastTone.WARN)
            return null
        }
        if (st.catalog.actions.none { it.name == action }) {
            toast("Azione non disponibile in questo contesto", UiToastTone.WARN)
            return null
        }
        if (st.pendingActions.containsKey(action)) return null
        val requestId = "cmd-${requestSeq.incrementAndGet()}"
        _state.update { it.copy(pendingActions = it.pendingActions + (action to requestId)) }
        val payload = buildJsonObject {
            put("type", "command")
            put("requestId", requestId)
            put("action", action)
            if (holdMs != null) put("holdMs", holdMs)
        }.toString()
        val sent = socket?.send(payload) == true
        if (!sent) {
            _state.update { it.copy(pendingActions = it.pendingActions - action) }
            toast("Host non collegato: comando non inviato", UiToastTone.WARN)
            return null
        }
        return requestId
    }

    fun updateRule(rule: RuleConfig) {
        val st = _state.value
        if (!st.connected || st.localLinkLost || socket == null) {
            toast("Host non collegato: regola non salvata", UiToastTone.CRIT)
            return
        }
        val requestId = "rule-${requestSeq.incrementAndGet()}"
        val payload = buildJsonObject {
            put("type", "updateRule")
            put("requestId", requestId)
            put("rule", json.encodeToJsonElement(RuleConfig.serializer(), rule))
        }.toString()
        if (socket?.send(payload) != true) {
            toast("Invio non riuscito: regola non salvata", UiToastTone.CRIT)
        }
    }

    fun ack(alertId: String) {
        if (socket == null) return
        socket?.send(buildJsonObject {
            put("type", "ack")
            put("alertId", alertId)
        }.toString())
    }

    fun snooze(alertId: String, minutes: Int = 2) {
        if (socket == null) return
        socket?.send(buildJsonObject {
            put("type", "snooze")
            put("alertId", alertId)
            put("minutes", minutes)
        }.toString())
    }

    // -----------------------------------------------------------------------------------------

    private fun connectSaved() {
        val profile = saved ?: return
        handshakeAuthError = null
        connectingAsPairing = false
        pairingInvite = null
        _state.update { it.copy(pairing = false, connected = false, localLinkLost = true, pairError = null) }
        openSocket(profile.host, profile.port, profile.fingerprint, token = profile.token, pairing = null, profile = profile)
    }

    private fun openSocket(host: String, port: Int, fingerprint: String, token: String?, pairing: Invite?, profile: PairedServer? = null) {
        val id = connSeq.incrementAndGet()
        activeConn = id
        lastSnapshotAt = SystemClock.elapsedRealtime()
        val client = buildClient(fingerprint)
        wsClient?.dispatcher?.executorService?.shutdown()
        wsClient = client
        val request = Request.Builder().url("wss://$host:$port/ws").build()
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (activeConn != id) return
                val hello = buildJsonObject {
                    put("type", "hello")
                    put("protocol", 1)
                    put("deviceName", Build.MODEL?.takeIf { it.isNotBlank() } ?: "Tablet Android")
                    if (pairing != null) {
                        put("pairingCode", pairing.pairingCode)
                    } else if (token != null) {
                        put("token", token)
                    }
                }.toString()
                webSocket.send(hello)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (activeConn != id) return
                handleMessage(id, text, pairing, profile)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (activeConn != id) return
                webSocket.close(1000, null)
                handleDisconnected(id)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnected(id)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnected(id)
            }
        }
        val ws = client.newWebSocket(request, listener)
        socket = ws
    }

    private fun handleMessage(id: Long, text: String, pairing: Invite?, profile: PairedServer?) {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (_: Exception) {
            return
        }
        when (root["type"]?.jsonPrimitive?.contentOrNull) {
            "welcome" -> {
                val protocol = root["protocol"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                if (protocol != 1) {
                    handshakeAuthError = "Versione del protocollo non supportata: aggiorna l'app o l'Host."
                    socket?.close(1000, "protocol")
                    return
                }
                val demo = root.bool("demo")
                val readOnly = root.bool("readOnly")
                val hostName = root["hostName"]?.jsonPrimitive?.contentOrNull ?: "StarPanels Host"
                val deviceId = root["deviceId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val rawToken = root["token"]?.jsonPrimitive?.contentOrNull
                reconnectAttempt = 0
                reconnectJob?.cancel()
                handshakeAuthError = null
                if (pairing != null) {
                    if (rawToken.isNullOrBlank()) {
                        handshakeAuthError = "L'Host non ha rilasciato un token di abbinamento."
                        socket?.close(1000, "no token")
                        return
                    }
                    val newProfile = PairedServer(
                        host = pairing.host,
                        port = pairing.port,
                        fingerprint = pairing.fingerprint,
                        token = rawToken,
                        deviceId = deviceId,
                        hostName = hostName,
                        demo = demo,
                    )
                    saved = newProfile
                    saveSaved(newProfile)
                    pairingInvite = null
                    connectingAsPairing = false
                    _state.update {
                        it.copy(
                            server = newProfile,
                            pairing = false,
                            pairError = null,
                            connected = true,
                            localLinkLost = false,
                            hostName = hostName,
                            demo = demo,
                            readOnly = readOnly,
                            catalog = Catalog(),
                            snapshot = null,
                            pendingActions = emptyMap(),
                        )
                    }
                } else {
                    val base = saved ?: profile ?: return
                    val updated = base.copy(hostName = hostName, demo = demo)
                    saved = updated
                    saveSaved(updated)
                    _state.update {
                        it.copy(
                            server = updated,
                            pairing = false,
                            pairError = null,
                            connected = true,
                            localLinkLost = false,
                            hostName = hostName,
                            demo = demo,
                            readOnly = readOnly,
                            pendingActions = emptyMap(),
                        )
                    }
                }
                lastSnapshotAt = SystemClock.elapsedRealtime()
                startWatchdog(id)
            }

            "catalog" -> {
                val data = root["data"] as? JsonObject ?: return
                val catalog = try {
                    json.decodeFromJsonElement<Catalog>(data)
                } catch (_: Exception) {
                    return
                }
                _state.update { it.copy(catalog = catalog) }
            }

            "snapshot" -> {
                val data = root["data"] as? JsonObject ?: return
                val snapshot = try {
                    json.decodeFromJsonElement<Snapshot>(data)
                } catch (_: Exception) {
                    return
                }
                lastSnapshotAt = SystemClock.elapsedRealtime()
                // readOnly can be toggled from the admin dashboard while the tablet is connected:
                // always mirror the Host's current flag so the UI disables controls immediately.
                _state.update { it.copy(snapshot = snapshot, localLinkLost = false, readOnly = snapshot.link.readOnly) }
                notifier.onSnapshot(snapshot)
            }

            "commandResult" -> {
                val requestId = root["requestId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val action = root["action"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val status = root["status"]?.jsonPrimitive?.contentOrNull ?: "FAILED"
                val message = root["message"]?.jsonPrimitive?.contentOrNull
                _state.update { st ->
                    val pending = st.pendingActions.filterValues { it != requestId }
                    if (status == "OK") st.copy(pendingActions = pending)
                    else st.copy(pendingActions = pending)
                }
                if (status != "OK") {
                    val tone = if (status == "READ_ONLY" || status == "FAILED") UiToastTone.CRIT else UiToastTone.WARN
                    toast(message ?: commandErrorMessage(status, action), tone)
                }
            }

            "ruleResult" -> {
                val ok = root.bool("ok")
                val message = root["message"]?.jsonPrimitive?.contentOrNull
                if (ok) toast("Regola salvata", UiToastTone.INFO)
                else toast(message ?: "Regola non salvata", UiToastTone.CRIT)
            }

            "error" -> {
                val code = root["code"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val message = root["message"]?.jsonPrimitive?.contentOrNull ?: "Errore dell'Host"
                handleHostError(code, message, id)
            }
        }
    }

    private fun handleHostError(code: String, message: String, id: Long) {
        when (code) {
            "UNAUTHORIZED", "PAIRING_REJECTED", "PAIRING_REQUIRED", "PROTOCOL_UNSUPPORTED" -> {
                if (connectingAsPairing) {
                    handshakeAuthError = message
                } else {
                    // Stored token was revoked/invalid: forget it and go back to pairing with a clear error.
                    val oldSocket = socket
                    saved = null
                    saveSaved(null)
                    cancelJobs()
                    activeConn = 0
                    socket = null
                    _state.update {
                        it.copy(
                            server = null,
                            connected = false,
                            localLinkLost = false,
                            pairing = false,
                            pairError = message,
                            snapshot = null,
                            catalog = Catalog(),
                            pendingActions = emptyMap(),
                        )
                    }
                    oldSocket?.close(1000, "unauthorized")
                }
            }
            else -> if (_state.value.connected) toast(message, UiToastTone.WARN)
        }
    }

    private fun handleDisconnected(id: Long) {
        synchronized(this) {
            if (activeConn != id) return
            activeConn = 0
            socket = null
            watchdogJob?.cancel()
            watchdogJob = null
        }
        val authError = handshakeAuthError
        if (connectingAsPairing) {
            connectingAsPairing = false
            pairingInvite = null
            _state.update {
                it.copy(
                    pairing = false,
                    connected = false,
                    localLinkLost = false,
                    pairError = authError ?: "Impossibile raggiungere l'Host. Controlla che sia avviato e che il tablet sia sulla stessa rete Wi-Fi.",
                    pendingActions = emptyMap(),
                )
            }
            return
        }
        if (saved == null) {
            // Auth failure path already moved the UI to pairing; do not schedule reconnect.
            _state.update { it.copy(connected = false, localLinkLost = false, pendingActions = emptyMap()) }
            return
        }
        _state.update { it.copy(connected = false, localLinkLost = true, pendingActions = emptyMap()) }
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        if (saved == null) return
        reconnectJob?.cancel()
        reconnectAttempt++
        val delayMs = when {
            reconnectAttempt <= 1 -> 1_000L
            reconnectAttempt == 2 -> 2_000L
            reconnectAttempt == 3 -> 4_000L
            else -> 6_000L
        }
        reconnectJob = scope.launch {
            delay(delayMs)
            if (saved != null && activeConn == 0L && !connectingAsPairing) {
                connectSaved()
            }
        }
    }

    private fun startWatchdog(id: Long) {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive) {
                delay(400)
                if (activeConn != id) break
                val elapsed = SystemClock.elapsedRealtime() - lastSnapshotAt
                if (elapsed > 4_800) {
                    socket?.cancel()
                    break
                } else if (elapsed > 2_300) {
                    _state.update { if (it.connected && !it.localLinkLost) it.copy(localLinkLost = true) else it }
                }
            }
        }
    }

    private fun cancelJobs() {
        reconnectJob?.cancel()
        reconnectJob = null
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun toast(message: String, tone: UiToastTone) {
        // Buffer full: drop the toast rather than blocking a socket thread.
        _toasts.tryEmit(UiToast(message, tone))
    }

    private fun buildClient(fingerprint: String): OkHttpClient {
        val trustManager = PinnedTrustManager(fingerprint)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true } // the self-signed leaf certificate is pinned by SHA-256
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .pingInterval(6, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private fun loadSaved(): PairedServer? {
        val raw = prefs.getString(KEY_SERVER, null) ?: return null
        return try {
            json.decodeFromString(PairedServer.serializer(), raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveSaved(profile: PairedServer?) {
        val editor = prefs.edit()
        if (profile == null) editor.remove(KEY_SERVER) else editor.putString(KEY_SERVER, json.encodeToString(PairedServer.serializer(), profile))
        editor.apply()
    }

    private fun commandErrorMessage(status: String, action: String): String = when (status) {
        "READ_ONLY" -> "Host in modalità solo lettura"
        "UNKNOWN_ACTION" -> "Azione non disponibile in questo contesto"
        "HOLD_NOT_ALLOWED" -> "Questa azione non supporta la pressione prolungata"
        "RATE_LIMITED" -> "Attendi un istante prima di ripetere la stessa azione"
        "MAP_INACTIVE" -> "Azione non disponibile in questo momento"
        "FILTERED" -> "Il gioco sta bloccando l'azione in questo momento"
        "NOT_CONNECTED" -> "Gioco non collegato: comando non inviato"
        "FAILED" -> "Comando non riuscito ($action)"
        else -> "Comando non riuscito: $status"
    }

    private fun JsonObject.bool(key: String): Boolean = this[key]?.jsonPrimitive?.contentOrNull == "true"

    private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    companion object {
        private const val KEY_SERVER = "paired_server"
    }
}

/** Trust manager that accepts exactly one self-signed leaf certificate, identified by SHA-256. */
private class PinnedTrustManager(fingerprintHex: String) : X509TrustManager {
    private val expected = fingerprintHex.trim().lowercase().replace(":", "")

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("Il server non ha presentato un certificato")
        val actual = MessageDigest.getInstance("SHA-256").digest(leaf.encoded).joinToString("") { "%02x".format(it) }
        if (actual != expected) {
            throw CertificateException("L'impronta TLS dell'Host non corrisponde al QR di abbinamento")
        }
    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
