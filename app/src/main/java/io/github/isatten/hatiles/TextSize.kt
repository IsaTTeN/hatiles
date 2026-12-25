package io.github.isatten.hatiles

import androidx.annotation.StringRes

/**
 * Sizes of the texts of the widgets and of the window they open, on top of the size set in the
 * phone. The screens of the app itself only follow the phone.
 */
enum class TextSize(val scale: Float, @param:StringRes val label: Int) {
    NORMAL(1f, R.string.text_normal),
    LARGE(1.25f, R.string.text_large),
    HUGE(1.5f, R.string.text_huge),
}
