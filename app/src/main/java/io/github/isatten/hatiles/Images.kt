package io.github.isatten.hatiles

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Icons uploaded by the user, copied into the app's private storage. */
object Images {
    /** Enough for the confirmation overlay; the widget and the car get [SMALL] ones. */
    const val STORED = 512
    const val SMALL = 192
    private const val UNUSED_FOR = 24 * 3600 * 1000L
    private val cache = LruCache<String, Bitmap>(24)

    private fun folder(context: Context) = File(context.filesDir, "icons")
    private val NAME = Regex("[0-9a-f-]{36}\\.png")

    /** Names are always made up by [import]; anything else could point out of the folder. */
    fun isValidName(name: String) = NAME.matches(name)
    fun file(context: Context, name: String) = File(folder(context), name)
    fun usedBy(widgets: Collection<WidgetConfig>): Set<String> =
        widgets.flatMap { it.buttons }.flatMap { listOfNotNull(it.closedImage, it.openImage, it.unlockedImage) }.filter(::isValidName).toSet()

    /** Copies the picture, reduced and without its metadata, and returns the name it is kept under. */
    suspend fun import(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val bitmap = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > STORED) {
                    decoder.setTargetSize(
                        (info.size.width * STORED / longest).coerceAtLeast(1), (info.size.height * STORED / longest).coerceAtLeast(1),
                    )
                }
            }
        } catch (e: SecurityException) {
            throw IOException(e)
        }
        val name = "${UUID.randomUUID()}.png"
        val folder = folder(context).apply { mkdirs() }
        File(folder, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        name
    }

    /** The picture with its longest side at [size] pixels at most, or null if it is gone. */
    fun load(context: Context, name: String, size: Int): Bitmap? {
        val key = "$name@$size"
        cache[key]?.let { return it }
        val stored = BitmapFactory.decodeFile(file(context, name).path) ?: return null
        val longest = max(stored.width, stored.height)
        val bitmap = if (longest <= size) stored else stored.scale(
            (stored.width * size / longest).coerceAtLeast(1), (stored.height * size / longest).coerceAtLeast(1),
        )
        cache.put(key, bitmap)
        return bitmap
    }

    /** What does not come from the resources of the app: an uploaded picture, or the logo of Home Assistant. */
    fun small(context: Context, button: ButtonConfig, phase: Phase): Bitmap? =
        imageOf(button, phase)?.let { load(context, it, SMALL) } ?: HomeApp.logo(context, drawableOf(button, phase), SMALL)

    /** Deletes the pictures no button uses, sparing recent ones: they may be in an unsaved edit. */
    fun clean(context: Context, data: AppData) {
        val used = usedBy(data.widgets.values + data.spare)
        val limit = System.currentTimeMillis() - UNUSED_FOR
        folder(context).listFiles()?.forEach { if (it.name !in used && it.lastModified() < limit) it.delete() }
    }
}

/** The uploaded picture for that phase, or the built-in drawing. */
@Composable
fun ButtonImage(button: ButtonConfig, phase: Phase, description: String?, modifier: Modifier) {
    val context = LocalContext.current
    val name = imageOf(button, phase)
    val own = remember(name) { name?.let { Images.load(context, it, 512) }?.asImageBitmap() }
    if (own != null) Image(own, description, modifier)
    else DrawingImage(drawableOf(button, phase), description, modifier)
}

/** A built-in drawing, or the logo it stands in for. */
@Composable
fun DrawingImage(@DrawableRes drawing: Int, description: String?, modifier: Modifier) {
    val context = LocalContext.current
    val logo = remember(drawing) { HomeApp.logo(context, drawing, 512)?.asImageBitmap() }
    if (logo != null) Image(logo, description, modifier) else Image(painterResource(drawing), description, modifier)
}
