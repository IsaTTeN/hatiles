package io.github.isatten.hatiles

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri

/**
 * Stands for all the updates of Home Assistant together, as if it were an entity: on if any is
 * waiting. Those skipped by the user do not count, because Home Assistant turns them off.
 */
const val UPDATES = "update.*"

fun isUpdate(entity: String) = domainOf(entity) == "update"

/** The state of [UPDATES], given those of the updates. */
fun updatesIn(states: Map<String, String>) = if (states.any { (id, state) -> id != UPDATES && isUpdate(id) && state == "on" }) "on" else "off"

/** Turns a button into the one that opens Home Assistant. */
fun openingHome(button: ButtonConfig, name: String) = button.copy(
    entity = UPDATES, name = button.name.ifBlank { name }, hold = false, car = false, inverted = false,
    service = null, stateEntity = null, closeEntity = null, closeService = null, doorEntity = null,
)

/** Undoes [openingHome], so that the button can be given something else to do. */
fun leavingHome(button: ButtonConfig, name: String) = if (!button.opensHome) button else button.copy(
    entity = "", name = button.name.takeIf { it != name }.orEmpty(), car = true, blink = emptyMap(),
    icon = button.icon.takeIf { it != IconKind.HOME_ASSISTANT } ?: IconKind.GARAGE,
)

/** The official Home Assistant app, if it is on the phone. */
object HomeApp {
    private val PACKAGES = listOf("io.homeassistant.companion.android", "io.homeassistant.companion.android.minimal")
    private val COLORS = mapOf(
        R.drawable.ic_home_assistant_closed to 0xFF18A7DE.toInt(),
        R.drawable.ic_home_assistant_open to 0xFFF57C00.toInt(),
        R.drawable.ic_home_assistant_moving to 0xFF78909C.toInt(),
    )
    private val cache = LruCache<String, Bitmap>(9)

    /** Opens the app or, without it, the website of the user's server. */
    fun intent(context: Context, data: AppData): Intent {
        PACKAGES.firstNotNullOfOrNull(context.packageManager::getLaunchIntentForPackage)?.let { return it }
        val url = data.externalUrl.ifEmpty { data.localUrl }
        val intent = if (url.isEmpty()) Intent(context, MainActivity::class.java) else Intent(Intent.ACTION_VIEW, url.toUri())
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * The logo of Home Assistant in the colour of one of the drawings that stand in for it, or null
     * for any other drawing. It is a trademark, so it is not part of HAtiles: it is taken from the
     * icon of the installed app and, without it, the stand-in is what is seen.
     */
    fun logo(context: Context, @DrawableRes drawing: Int, size: Int): Bitmap? {
        val color = COLORS[drawing] ?: return null
        val key = "$drawing@$size"
        cache[key]?.let { return it }
        val layer = PACKAGES.firstNotNullOfOrNull { layerOf(context, it) } ?: return null
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        canvas.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size * 0.24f, size * 0.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        // Of the 108 units of a layer, launchers show the 72 in the middle.
        layer.setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4)
        layer.setTint(Color.WHITE)
        layer.draw(canvas)
        cache.put(key, bitmap)
        return bitmap
    }

    /** Read from the resources of the app: asking the system would bring the shape or theme of the launcher. */
    private fun layerOf(context: Context, name: String) = try {
        val manager = context.packageManager
        val app = manager.getApplicationInfo(name, 0)
        val icon = manager.getResourcesForApplication(app).getDrawable(app.icon, null) as? AdaptiveIconDrawable
        ((if (Build.VERSION.SDK_INT >= 33) icon?.monochrome else null) ?: icon?.foreground)?.mutate()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: android.content.res.Resources.NotFoundException) {
        null
    }
}
