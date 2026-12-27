package io.github.isatten.hatiles

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.car.app.connection.CarConnection
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.notification.CarNotificationManager
import androidx.car.app.notification.CarPendingIntent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Observer
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/**
 * Something in Home Assistant that tells that the user is getting somewhere: a person that enters
 * a zone, or a helper turned on by an automation. HAtiles never asks for the location itself.
 */
@Serializable
data class Arrival(val entity: String, val state: String)

const val MAX_ARRIVALS = 10
val ARRIVAL_DOMAINS = setOf("person", "device_tracker", "input_boolean", "binary_sensor")

fun arrivalOf(entity: String) = Arrival(entity, if (domainOf(entity) in setOf("person", "device_tracker")) "home" else "on")

/** An arrival noticed later than this, after being out of coverage, is no longer news. */
private const val FRESH = 5 * 60_000L

/** The arrival that has just happened, if any: only a change from another known state counts. */
fun arrivalIn(data: AppData, readings: Map<String, Reading>, now: Long): Arrival? = data.arrivals.find { arrival ->
    val before = data.states[arrival.entity]
    val reading = readings[arrival.entity]
    val wanted = arrival.state.trim()
    wanted.isNotEmpty() && before != null && before !in setOf("unavailable", "unknown") && reading != null &&
        !before.equals(wanted, ignoreCase = true) && reading.state.equals(wanted, ignoreCase = true) &&
        now - (reading.since ?: now) < FRESH
}

/** Notification on the screen of the car. Android Auto lets no app open by itself: it takes a tap. */
object CarAlert {
    private const val CHANNEL = "arrival"
    private const val ID = 2
    private const val VISIBLE_FOR = 10 * 60_000L
    private const val REPEAT_AFTER = 20_000L

    suspend fun showIfInCar(context: Context, arrival: Arrival) {
        if (isInCar(context)) insist(context, arrival.state.takeUnless { it.trim() in setOf("on", "home") })
    }

    /** The car shows it for a few seconds, maybe behind a message that came at the same time, so it is repeated once. */
    suspend fun insist(context: Context, place: String?, after: Long = REPEAT_AFTER) {
        if (!show(context, place)) return
        delay(after)
        if (isWaiting(context)) show(context, place)
    }

    /** Whether the notice has been neither opened nor dismissed. */
    private fun isWaiting(context: Context) =
        context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == ID }

    /** To be called once the buttons are on the screen of the car. */
    fun dismiss(context: Context) = NotificationManagerCompat.from(context).cancel(ID)

    private suspend fun isInCar(context: Context): Boolean = withContext(Dispatchers.Main) {
        val type = CarConnection(context).type
        withTimeoutOrNull(5_000) {
            suspendCancellableCoroutine { continuation ->
                val observer = object : Observer<Int> {
                    override fun onChanged(value: Int) {
                        type.removeObserver(this)
                        if (continuation.isActive) continuation.resume(value)
                    }
                }
                type.observeForever(observer)
                continuation.invokeOnCancellation { ContextCompat.getMainExecutor(context).execute { type.removeObserver(observer) } }
            }
        } == CarConnection.CONNECTION_TYPE_PROJECTION
    }

    private fun logo(context: Context) = checkNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher)).toBitmap(192, 192)

    /** Returns whether the notification could be posted. */
    fun show(context: Context, place: String?): Boolean {
        val manager = CarNotificationManager.from(context)
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!manager.areNotificationsEnabled() || (android.os.Build.VERSION.SDK_INT >= 33 && !allowed)) return false
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.arrival)).build(),
        )
        val title = place ?: context.getString(R.string.arrival_title)
        val text = context.getString(R.string.arrival_text)
        val onPhone = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val onCar = CarPendingIntent.getCarApp(
            context, 0, Intent().setComponent(ComponentName(context, CarService::class.java)), PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_logo_mono).setContentTitle(title).setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(onPhone).setAutoCancel(true).setTimeoutAfter(VISIBLE_FOR)
                .extend(
                    // Without icons of its own, some phones leave a blank square on the screen of the car.
                    CarAppExtender.Builder().setContentTitle(title).setContentText(text).setContentIntent(onCar)
                        .setSmallIcon(R.drawable.ic_logo_mono).setLargeIcon(logo(context))
                        .addAction(R.drawable.ic_logo_mono, context.getString(R.string.arrival_open), onCar)
                        .setImportance(NotificationManagerCompat.IMPORTANCE_HIGH).build(),
                ),
        )
        return true
    }
}
