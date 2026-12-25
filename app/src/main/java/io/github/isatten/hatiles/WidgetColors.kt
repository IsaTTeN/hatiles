package io.github.isatten.hatiles

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider

/** Background of the widgets. It can differ from the phone, whose wallpaper may ask for the other one. */
enum class WidgetTheme(@param:StringRes val label: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

/**
 * Colours of the widgets. The tiles are deep in both themes: the icons have white walls and
 * frames, which get lost on pale colours.
 */
enum class WidgetColor(private val light: Long, private val dark: Long) {
    BACKGROUND(0xFFF7FAFC, 0xFF161D25),
    TEXT(0xFF1B2530, 0xFFF2F5F8),
    MUTED(0xFF52616F, 0xFFAFBCC8),
    TILE_NEUTRAL(0xFF4A5A69, 0xFF2F3B47),
    TILE_OK(0xFF2B6B4D, 0xFF1F4D38),
    TILE_ALERT(0xFFA0522A, 0xFF6B3A1E),
    TILE_ON(0xFF80691F, 0xFF5E5220),
    TILE_BUSY(0xFF2A6296, 0xFF1F4A70);

    fun on(theme: WidgetTheme): ColorProvider = ColorProvider(
        day = Color(if (theme == WidgetTheme.DARK) dark else light),
        night = Color(if (theme == WidgetTheme.LIGHT) light else dark),
    )
}
