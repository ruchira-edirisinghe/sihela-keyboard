package lk.singlish.keyboard.ime

import android.content.Context
import android.content.res.Configuration
import lk.singlish.keyboard.Prefs

/** Colours for the keyboard, in the style of the Samsung keyboard. */
data class KeyboardTheme(
    val dark: Boolean,
    val background: Int,
    val key: Int,
    val keyFunction: Int,
    val keyPressed: Int,
    val label: Int,
    val labelHint: Int,
    val accent: Int,
    val onAccent: Int,
    val chip: Int,
    val divider: Int,
    val shadow: Int,
) {
    companion object {
        val LIGHT = KeyboardTheme(
            dark = false,
            background = 0xFFE9EBEF.toInt(),
            key = 0xFFFFFFFF.toInt(),
            keyFunction = 0xFFD5D8DE.toInt(),
            keyPressed = 0xFFBFC4CC.toInt(),
            label = 0xFF1B1C1F.toInt(),
            labelHint = 0xFF7A7F88.toInt(),
            accent = 0xFF2A6AF5.toInt(),
            onAccent = 0xFFFFFFFF.toInt(),
            chip = 0xFFFFFFFF.toInt(),
            divider = 0x22000000,
            shadow = 0x33000000,
        )
        val DARK = KeyboardTheme(
            dark = true,
            background = 0xFF141416.toInt(),
            key = 0xFF3A3A3E.toInt(),
            keyFunction = 0xFF29292D.toInt(),
            keyPressed = 0xFF55555B.toInt(),
            label = 0xFFF2F2F5.toInt(),
            labelHint = 0xFF9A9AA2.toInt(),
            accent = 0xFF4C8DFF.toInt(),
            onAccent = 0xFFFFFFFF.toInt(),
            chip = 0xFF2C2C30.toInt(),
            divider = 0x33FFFFFF,
            shadow = 0x66000000,
        )

        fun resolve(context: Context, prefs: Prefs): KeyboardTheme = when (prefs.theme) {
            "light" -> LIGHT
            "dark" -> DARK
            else -> {
                val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (night == Configuration.UI_MODE_NIGHT_YES) DARK else LIGHT
            }
        }
    }
}
