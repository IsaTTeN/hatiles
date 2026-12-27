package io.github.isatten.hatiles

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Environment
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What a backup holds. The token is left out on purpose: the file is not encrypted. */
@Serializable
data class BackupData(
    val format: Int = Backup.FORMAT,
    val localUrl: String = "",
    val externalUrl: String = "",
    val live: Boolean = false,
    val transparency: Int = 0,
    val textSize: TextSize = TextSize.NORMAL,
    val widgetTheme: WidgetTheme = WidgetTheme.SYSTEM,
    val widgets: Map<Int, WidgetConfig> = emptyMap(),
    val spare: List<WidgetConfig> = emptyList(),
    val arrivals: List<Arrival> = emptyList(),
)

/** Saves the settings and the uploaded pictures to a zip file, and brings them back. */
object Backup {
    const val FORMAT = 1
    private const val SETTINGS = "settings.json"
    private const val ICONS = "icons/"
    private const val MAX_SETTINGS = 1 shl 20
    private const val MAX_ICON = 4 shl 20
    private const val MAX_ICONS = 500
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun newName() = "hatiles-${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))}.zip"

    /** Outside the internal storage so that it can be copied from a computer; removed with the app. */
    private fun folder(context: Context) =
        context.getExternalFilesDir("backups") ?: throw IOException("Storage not available")

    /** The backups in the app's folder, newest first. */
    fun list(context: Context): List<File> = try {
        folder(context).listFiles { file -> file.extension == "zip" }.orEmpty().sortedByDescending { it.name }
    } catch (_: IOException) {
        emptyList()
    }

    suspend fun saveToAppFolder(context: Context): String = withContext(Dispatchers.IO) {
        val file = File(folder(context), newName())
        try {
            file.outputStream().use { write(context, it) }
        } catch (e: IOException) {
            file.delete()
            throw e
        }
        file.name
    }

    suspend fun saveToDownloads(context: Context): String = withContext(Dispatchers.IO) {
        val name = newName()
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            // Hidden from other apps until it is complete.
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("Downloads not available")
        try {
            (resolver.openOutputStream(uri) ?: throw IOException("Downloads not available")).use { write(context, it) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
        name
    }

    private fun write(context: Context, output: OutputStream) {
        val data = Store.data.value
        val backup = BackupData(
            localUrl = data.localUrl, externalUrl = data.externalUrl, live = data.live, transparency = data.transparency,
            textSize = data.textSize, widgetTheme = data.widgetTheme, widgets = data.widgets, spare = data.spare,
            arrivals = data.arrivals,
        )
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(SETTINGS))
            zip.write(json.encodeToString(backup).toByteArray())
            Images.usedBy(data.widgets.values + data.spare).map { Images.file(context, it) }.filter { it.exists() }.forEach { file ->
                zip.putNextEntry(ZipEntry(ICONS + file.name))
                file.inputStream().use { it.copyTo(zip) }
            }
        }
    }

    /**
     * Replaces the settings with those of a backup; [placed] are the widgets now on the home
     * screen. Nothing changes unless the whole file is valid.
     */
    suspend fun restore(context: Context, input: InputStream, placed: Set<Int>) = withContext(Dispatchers.IO) {
        var settings: ByteArray? = null
        val icons = mutableMapOf<String, ByteArray>()
        try {
            ZipInputStream(input).use { zip ->
                generateSequence { zip.nextEntry }.forEach { entry ->
                    val icon = entry.name.removePrefix(ICONS)
                    if (entry.name == SETTINGS) settings = zip.readUpTo(MAX_SETTINGS)
                    else if (Images.isValidName(icon) && icons.size < MAX_ICONS) icons[icon] = zip.readUpTo(MAX_ICON)
                }
            }
            val backup = json.decodeFromString<BackupData>(String(settings ?: throw IOException("Not a backup")))
            if (backup.format > FORMAT) throw IOException("Made by a newer version")
            icons.values.forEach(::checkIcon)
            icons.forEach { (name, bytes) -> Images.file(context, name).apply { parentFile?.mkdirs() }.writeBytes(bytes) }
            Store.update { merge(it, backup, placed) }
        } catch (e: IllegalArgumentException) {
            throw IOException(e)
        }
    }

    /** The file can come from anywhere: it must not make the app read without end. */
    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = read(buffer)
            if (count < 0) return output.toByteArray()
            output.write(buffer, 0, count)
            if (output.size() > limit) throw IOException("Too large")
        }
    }

    private fun checkIcon(bytes: ByteArray) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..Images.STORED || bounds.outHeight !in 1..Images.STORED) throw IOException("Invalid picture")
    }

    /**
     * Launchers number widgets as they are placed, so after reinstalling the numbers are others.
     * Each saved widget goes to the one with its number, else to one still not set up and, when
     * there are none left, it is kept aside until the user places another.
     */
    fun merge(data: AppData, backup: BackupData, placed: Set<Int>): AppData {
        val saved = backup.widgets.mapValues { (_, widget) -> widget.sanitized() }
        val (same, others) = saved.entries.partition { it.key in placed }
        val widgets = data.widgets + same.associate { it.key to it.value }
        val free = placed.filter { widgets[it]?.buttons.isNullOrEmpty() }
        val adopted = free.zip(others.map { it.value }).toMap()

        val localUrl = HaClient.normalizeUrl(backup.localUrl) ?: throw IllegalArgumentException("Invalid URL")
        val externalUrl = HaClient.normalizeUrl(backup.externalUrl) ?: throw IllegalArgumentException("Invalid URL")
        // A token must never be sent to an address its owner did not type along with it.
        val sameServer = localUrl == data.localUrl && externalUrl == data.externalUrl
        return data.copy(
            localUrl = localUrl, externalUrl = externalUrl, token = if (sameServer) data.token else "",
            live = backup.live, transparency = backup.transparency.coerceIn(0, 100), textSize = backup.textSize,
            widgetTheme = backup.widgetTheme,
            widgets = widgets + adopted,
            spare = others.drop(adopted.size).map { it.value } + backup.spare.map { it.sanitized() },
            arrivals = backup.arrivals.take(MAX_ARRIVALS),
            offline = true, authFailed = false,
        )
    }

    private fun isPicture(name: String) = Images.isValidName(name) || builtInOf(name) != null

    private fun WidgetConfig.sanitized(): WidgetConfig = copy(
        perRow = perRow.takeIf(ROW_SIZES::contains) ?: ROW_SIZES.first(),
        buttons = buttons.take(ROW_SIZES.max() * ROWS).map { it.migrated() }.map { button ->
            button.copy(
                holdMs = button.holdMs.coerceIn(500, 5000),
                blink = button.blink.mapValues { (_, rule) -> rule.copy(after = rule.after.coerceIn(0, MAX_BLINK_AFTER)) },
                closedImage = button.closedImage?.takeIf(::isPicture),
                openImage = button.openImage?.takeIf(::isPicture),
                unlockedImage = button.unlockedImage?.takeIf(::isPicture),
            )
        },
    )
}
