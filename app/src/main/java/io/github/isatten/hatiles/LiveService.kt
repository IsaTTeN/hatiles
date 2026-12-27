package io.github.isatten.hatiles

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** Optional: keeps a WebSocket open so that the widgets change the moment Home Assistant does. */
class LiveService : Service() {
    private data class Target(val bases: List<String>, val token: String, val entities: Set<String>, val rejected: Boolean)
    private enum class End { NOT_CONNECTED, DROPPED, REJECTED }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val http = HaClient.READ_HTTP.newBuilder().pingInterval(60, TimeUnit.SECONDS).build()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { wake.trySend(Unit) }
    }
    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Doze may have silenced the socket while the phone slept.
            wake.trySend(Unit)
            scope.launch { Home.refresh() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(networkCallback)
        ContextCompat.registerReceiver(this, unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch {
            Store.data.map { Target(it.bases, it.token, it.followed, it.authFailed) }.distinctUntilChanged().collectLatest(::keepConnected)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        return START_STICKY
    }

    override fun onDestroy() {
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
        unregisterReceiver(unlocked)
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun keepConnected(target: Target) {
        if (target.rejected || target.bases.isEmpty() || target.token.isEmpty() || target.entities.isEmpty()) return
        var wait = 2_000L
        while (true) {
            var end = End.NOT_CONNECTED
            for (base in target.bases) {
                end = session(base, target)
                if (end == End.DROPPED) break
            }
            when (end) {
                End.REJECTED -> {
                    Home.markFailed(AuthException())
                    return
                }
                End.DROPPED -> wait = 2_000L
                End.NOT_CONNECTED -> Home.markFailed(IOException("Not connected"))
            }
            withTimeoutOrNull(wait) { wake.receive() }
            wait = (wait * 2).coerceAtMost(300_000L)
        }
    }

    /** Stays in a WebSocket session until it ends. */
    private suspend fun session(base: String, target: Target): End = suspendCancellableCoroutine { continuation ->
        val socket = http.newWebSocket(Request.Builder().url("$base/api/websocket").build(), object : WebSocketListener() {
            private var end = End.NOT_CONNECTED

            private fun finish() { if (continuation.isActive) continuation.resume(end) }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!continuation.isActive) return
                try {
                    val message = Json.parseToJsonElement(text).jsonObject
                    when (message["type"]?.jsonPrimitive?.content) {
                        "auth_required" -> webSocket.send(HaMessages.auth(target.token))
                        "auth_ok" -> {
                            end = End.DROPPED
                            webSocket.send(HaMessages.subscribe(target.entities))
                        }
                        "auth_invalid" -> {
                            end = End.REJECTED
                            webSocket.cancel()
                        }
                        "event" -> HaMessages.statesIn(message).let { if (it.isNotEmpty()) Home.applyStates(it) }
                    }
                } catch (e: IllegalArgumentException) {
                    Log.w("LiveService", "Unexpected message", e)
                    webSocket.cancel()
                }
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); finish() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = finish()
        })
        continuation.invokeOnCancellation { socket.cancel() }
    }

    private fun startInForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("live", getString(R.string.live_channel), NotificationManager.IMPORTANCE_MIN),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, "live")
            .setSmallIcon(R.drawable.ic_logo_mono)
            .setContentTitle(getString(R.string.live_notification))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notification, type)
    }

    companion object {
        /** Starts or stops the service to match the settings. */
        fun sync(context: Context) {
            val intent = Intent(context, LiveService::class.java)
            val data = Store.data.value
            if (data.live && data.configured) {
                try {
                    context.startForegroundService(intent)
                } catch (e: IllegalStateException) {
                    // Android forbids starting it from the background; opening the app will.
                    Log.w("LiveService", "Not started from the background", e)
                }
            } else {
                context.stopService(intent)
            }
        }
    }
}
