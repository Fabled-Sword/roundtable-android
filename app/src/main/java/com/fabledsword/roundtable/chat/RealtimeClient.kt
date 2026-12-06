package com.fabledsword.roundtable.chat

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.fabledsword.roundtable.api.BaseUrlInterceptor
import com.fabledsword.roundtable.di.ApplicationScope
import com.fabledsword.roundtable.voice.VoiceInbound
import com.fabledsword.roundtable.voice.parseVoiceFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app-wide chat WebSocket (`/api/chat/ws`). Auto-connects while anyone
 * collects [events] (ref-counted via the flow's subscription count) and tears down
 * when the last collector leaves; auto-reconnects (2s) on drop, sends a 30s
 * app-level `ping` for presence, and buffers outbound frames until OPEN.
 *
 * The handshake reuses the shared OkHttp client, so its interceptors attach the
 * session cookie and retarget the placeholder host to the live server — the WS is
 * cookie-authenticated exactly like every REST call.
 */
@Singleton
class RealtimeClient @Inject constructor(
    okHttp: OkHttpClient,
    @ApplicationScope private val scope: CoroutineScope,
    private val json: Json,
    @ApplicationContext context: Context,
    private val visibility: AppVisibility,
) {
    // A WS needs no read timeout (it idles between events) and its own keepalive
    // ping for dead-connection detection at the socket level.
    private val client = okHttp.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(SOCKET_PING_SECONDS, TimeUnit.SECONDS)
        .build()

    private val eventsFlow = MutableSharedFlow<RealtimeEvent>(
        extraBufferCapacity = EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<RealtimeEvent> = eventsFlow.asSharedFlow()

    private val voiceFramesFlow = MutableSharedFlow<VoiceInbound>(
        extraBufferCapacity = EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Inbound voice-* signaling frames, split from [events] so the voice layer can
     *  subscribe without touching chat handling. */
    val voiceFrames: SharedFlow<VoiceInbound> = voiceFramesFlow.asSharedFlow()

    private val notificationsFlow = MutableSharedFlow<NotificationFrame>(
        extraBufferCapacity = EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** "Something happened that concerns you", split off for the same reason as
     *  [voiceFrames]: the delivery service subscribes to this alone and has no
     *  business receiving typing pings. Collecting it also holds the socket
     *  open, which is how background delivery works at all. */
    val notifications: SharedFlow<NotificationFrame> = notificationsFlow.asSharedFlow()

    private val conversationsFlow = MutableSharedFlow<ConversationsFrame>(
        extraBufferCapacity = EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** "Your unread conversations may have changed": the delivery service
     *  re-reads them and updates the shade (ConversationNotifier). */
    val conversations: SharedFlow<ConversationsFrame> = conversationsFlow.asSharedFlow()

    private val reactionsFlow = MutableSharedFlow<ReactionUpdate>(
        extraBufferCapacity = EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Somebody reacted, to a message or to a post. Its own channel because a
     *  post belongs to no room, so it cannot be a [RealtimeEvent] — and routing
     *  the message half through [events] and the post half through here would
     *  be two parsers for one server frame. */
    val reactions: SharedFlow<ReactionUpdate> = reactionsFlow.asSharedFlow()

    private val connectedState = MutableStateFlow(false)

    /** Whether the socket is currently up.
     *
     *  Exposed so a screen can refetch what it missed. Nothing is cached on this
     *  device — every list is in-memory state from a REST call — so a screen that
     *  stays open across a drop silently lacks whatever arrived meanwhile. That
     *  mattered less when a drop meant two seconds; with backoff a drop can mean
     *  minutes, so the transition back to true is the signal to reload. */
    val connected: StateFlow<Boolean> = connectedState.asStateFlow()

    private val lock = Any()
    private var webSocket: WebSocket? = null
    private var attempt = 0
    private var open = false
    private var wantConnection = false
    private val pending = ArrayDeque<String>()
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null

    init {
        watchNetwork(context)
        scope.launch {
            // Keep the socket up while ANY of the channels has a subscriber:
            // a live call stays connected with nothing collecting chat, the
            // delivery service keeps it up with the app in the background, and a
            // feed of cards holds it for reactions alone.
            combine(
                eventsFlow.subscriptionCount,
                voiceFramesFlow.subscriptionCount,
                notificationsFlow.subscriptionCount,
                reactionsFlow.subscriptionCount,
                conversationsFlow.subscriptionCount,
            ) { counts -> counts.sum() > 0 }
                .distinctUntilChanged()
                .collect { active -> setActive(active) }
        }
        // Opening the app is a visit straight away, not up to 30s later.
        scope.launch {
            visibility.looking.collect { looking -> if (looking) send(heartbeatFrame(looking = true)) }
        }
    }

    /** Tell the room's other members the viewer is typing (ephemeral; the receiver
     *  auto-expires it after ~4s, so callers throttle rather than debounce). */
    fun sendTyping(roomId: String) {
        send(
            buildJsonObject {
                put("type", "typing")
                put("room_id", roomId)
            }.toString(),
        )
    }

    /** Send a raw JSON frame (e.g. a typing ping); buffered until the socket opens. */
    fun send(frame: String) {
        synchronized(lock) {
            val ws = webSocket
            if (open && ws != null) {
                ws.send(frame)
            } else {
                if (pending.size >= MAX_PENDING) pending.removeFirst()
                pending.addLast(frame)
            }
        }
    }

    private fun setActive(active: Boolean) {
        synchronized(lock) {
            wantConnection = active
            if (active) openSocket() else closeSocket()
        }
    }

    private fun openSocket() {
        synchronized(lock) {
            if (webSocket != null) return
            val request = Request.Builder()
                .url("http://${BaseUrlInterceptor.PLACEHOLDER_HOST}/api/chat/ws")
                .build()
            webSocket = client.newWebSocket(request, listener)
        }
    }

    private fun closeSocket() {
        synchronized(lock) {
            wantConnection = false
            reconnectJob?.cancel()
            reconnectJob = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            open = false
            webSocket?.close(NORMAL_CLOSE, null)
            webSocket = null
            pending.clear()
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(ws: WebSocket, response: Response) = onConnected()

        override fun onMessage(ws: WebSocket, text: String) {
            // Each parser recognises one frame type and answers null for any
            // other, so the first to recognise the frame takes it; `tryEmit`
            // answers non-null, which stops the chain there. What is left is chat.
            parseVoiceFrame(json, text)?.let(voiceFramesFlow::tryEmit)
                ?: parseNotificationFrame(json, text)?.let(notificationsFlow::tryEmit)
                ?: parseConversationsFrame(json, text)?.let(conversationsFlow::tryEmit)
                ?: parseReactionFrame(json, text)?.let(reactionsFlow::tryEmit)
                ?: parseRealtimeEvent(json, text)?.let(eventsFlow::tryEmit)
        }

        override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) = onDropped()

        override fun onClosed(ws: WebSocket, code: Int, reason: String) = onDropped()
    }

    private fun onConnected() {
        synchronized(lock) {
            open = true
            attempt = 0
            connectedState.value = true
            while (pending.isNotEmpty()) webSocket?.send(pending.removeFirst())
            startHeartbeat()
        }
    }

    private fun onDropped() {
        synchronized(lock) {
            open = false
            connectedState.value = false
            webSocket = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            if (wantConnection) scheduleReconnect()
        }
    }

    /**
     * Try again later, with the wait growing each time.
     *
     * Background delivery keeps the socket wanted around the clock, so against a
     * server that is down overnight a flat two-second retry would be ~43,000
     * radio wakeups — a quiet server costing more battery than a busy one.
     *
     * The jitter is not decoration: without it every device in the community
     * reconnects in the same instant when the server comes back, which is the
     * moment it can least absorb a spike.
     */
    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val wait = backoffMillis(attempt)
        attempt++
        reconnectJob = scope.launch {
            delay(wait)
            synchronized(lock) { if (wantConnection && webSocket == null) openSocket() }
        }
    }

    /**
     * Retry the moment the network situation changes, instead of sitting out the
     * rest of a backoff that was waiting on exactly this.
     *
     * **This is a hint, never a gate.** The only thing that decides whether we
     * can reach the server is trying to reach the server. That distinction is
     * not pedantry for a self-hosted product: this server may live on the
     * community's LAN, so a Wi-Fi with no route to the wider internet is a
     * perfectly good network for our purposes — and an "is the internet up"
     * check would call it dead and sit there backing off while the server was
     * two metres away.
     *
     * Hence `registerNetworkCallback` with no INTERNET or VALIDATED capability
     * required, rather than `registerDefaultNetworkCallback`, which follows the
     * system's choice of default and prefers validated networks — the earlier
     * version of this did exactly the wrong thing on a LAN-only server.
     *
     * Losing a network is worth acting on too: it lets the next attempt start
     * from zero the instant something else comes up, instead of inheriting a
     * long wait earned against a network that is gone.
     */
    private fun watchNetwork(context: Context) {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        val anyNetwork = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .build()
        runCatching {
            manager.registerNetworkCallback(
                anyNetwork,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = retryNow()
                },
            )
        }
    }

    /** Something changed that might mean the server is reachable now. Start the
     *  next attempt from scratch rather than serving out a wait earned earlier. */
    private fun retryNow() {
        synchronized(lock) {
            attempt = 0
            if (wantConnection && webSocket == null) {
                reconnectJob?.cancel()
                openSocket()
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(HEARTBEAT_MS)
                send(heartbeatFrame(visibility.looking.value))
            }
        }
    }

    private companion object {
        const val SOCKET_PING_SECONDS = 20L
        const val HEARTBEAT_MS = 30_000L
        const val MAX_PENDING = 32
        const val EVENT_BUFFER = 64
        const val NORMAL_CLOSE = 1000
    }
}

/** The app-level heartbeat. `active` says whether a person is looking: the
 *  socket stays open in the background for notifications, and only an active
 *  heartbeat makes the member online or counts the day as a visit. Top-level,
 *  like [backoffMillis], because RealtimeClient is at detekt's function
 *  ceiling. */
internal fun heartbeatFrame(looking: Boolean): String = """{"type":"ping","active":$looking}"""

/** Exponential backoff with jitter: 2s, 4s, 8s … capped, then ±25%.
 *
 *  Top-level rather than a method because RealtimeClient is at detekt's
 *  eleven-function ceiling, and a pure calculation is the right thing to move
 *  out — it is also the only part of the reconnect policy worth reading alone.
 *
 *  `internal` rather than `private` so it can be tested: the cost of getting
 *  this wrong is a battery drained overnight against a server that is simply
 *  down, with nothing on screen to say so. */
internal fun backoffMillis(attempt: Int): Long {
    val doublings = attempt.coerceAtMost(RealtimeBackoff.MAX_DOUBLINGS)
    val base = (RealtimeBackoff.BASE_MS shl doublings).coerceAtMost(RealtimeBackoff.MAX_MS)
    val spread = 1.0 - RealtimeBackoff.SPREAD / 2 + Random.nextDouble() * RealtimeBackoff.SPREAD
    return (base * spread).toLong()
}

/** Constants for [backoffMillis], which lives outside the class that uses them. */
object RealtimeBackoff {
    const val BASE_MS = 2_000L

    /** Five minutes. Long enough that an overnight outage costs a couple of
     *  hundred attempts rather than tens of thousands; short enough that nobody
     *  waits long for a server that quietly came back — and the network callback
     *  usually beats it there anyway. */
    const val MAX_MS = 300_000L

    /** ±25% either side of the computed wait. */
    const val SPREAD = 0.5

    /** 2s << 8 = 512s, already past [MAX_MS]; stops the shift overflowing on a
     *  connection that has been failing for a very long time. */
    const val MAX_DOUBLINGS = 8
}
