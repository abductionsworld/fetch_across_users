
package com.example.myempty.myfetch

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.google.android.material.color.DynamicColors

object ThemeManager {

    const val KEY_PALETTE = "pref_theme_palette"
    const val KEY_DYNAMIC_COLOR = "dynamic_color_enabled"
    const val KEY_OLED_BLACK = "pref_oled_black"
    const val KEY_THEME_MODE = "pref_theme_mode"

    const val MODE_SYSTEM = "follow_system"
    const val MODE_LIGHT = "light"
    const val MODE_DARK = "dark"

    const val PALETTE_MONOCHROME = "MONOCHROME"
    const val PALETTE_PURPLE = "PURPLE"
    const val PALETTE_GREEN = "GREEN"
    const val PALETTE_BLUE = "BLUE"
    const val PALETTE_YELLOW = "YELLOW"
    const val PALETTE_CYAN = "CYAN"
const val PALETTE_ORANGE = "ORANGE"
const val PALETTE_RED = "RED"
const val PALETTE_ROSE = "ROSE"


   val paletteValues = arrayOf(
    PALETTE_MONOCHROME,
    PALETTE_PURPLE,
    PALETTE_BLUE,
    PALETTE_GREEN,
    PALETTE_YELLOW,
    PALETTE_CYAN,
    PALETTE_ORANGE,
    PALETTE_RED,
    PALETTE_ROSE
)

val paletteEntries = arrayOf(
    "Matte Monochrome",
    "Vibrant Purple",
    "Expressive Blue",
    "Expressive Green",
    "Champagne Gold",
    "Matte Cyan",
    "Matte Orange",
    "Matte Red",
    "Matte Rose"
)


    fun applyThemeMode(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val mode = prefs.getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM

        val nightMode = when (mode) {
            MODE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            MODE_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    /**
     * Call before super.onCreate() and setContentView().
     * Each Activity calls this independently.
     */
    fun applyColorPalette(activity: Activity) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)

        val palette = getPalette(activity)

        val styleRes = when (palette) {
            PALETTE_PURPLE -> R.style.Theme_MyFetch_Purple
            PALETTE_GREEN -> R.style.Theme_MyFetch_Green
            PALETTE_BLUE -> R.style.Theme_MyFetch_Blue
            PALETTE_YELLOW -> R.style.Theme_MyFetch_Yellow
            PALETTE_CYAN -> R.style.Theme_MyFetch_Cyan
PALETTE_ORANGE -> R.style.Theme_MyFetch_Orange
PALETTE_RED -> R.style.Theme_MyFetch_Red
PALETTE_ROSE -> R.style.Theme_MyFetch_Rose
            else -> R.style.Theme_MyFetch
        }

        // First apply the selected palette.
        activity.setTheme(styleRes)

        // Dynamic Color is optional and only applies to Monochrome.
        val dynamicEnabled = isDynamicColorEnabled(activity)

        if (
            palette == PALETTE_MONOCHROME &&
            dynamicEnabled &&
            DynamicColors.isDynamicColorAvailable()
        ) {
            DynamicColors.applyToActivityIfAvailable(activity)
        }

        // AMOLED overlays the selected palette without changing its accent.
        val oledEnabled = prefs.getBoolean(KEY_OLED_BLACK, false)

        if (oledEnabled && isDarkMode(activity)) {
            activity.theme.applyStyle(
                R.style.ThemeOverlay_MyFetch_Amoled,
                true
            )
        }
    }

    private fun isDarkMode(activity: Activity): Boolean {
    return when (getMode(activity)) {
        MODE_DARK -> true
        MODE_LIGHT -> false
        else -> {
            val nightMask =
                activity.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK

            nightMask == Configuration.UI_MODE_NIGHT_YES
        }
    }
}

    fun setMode(context: Context, mode: String) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putString(KEY_THEME_MODE, mode)
            .apply()

        applyThemeMode(context)
    }

    fun getMode(context: Context): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getString(KEY_THEME_MODE, MODE_SYSTEM) ?: MODE_SYSTEM
    }

    fun setPalette(activity: Activity, palette: String) {
        if (palette !in paletteValues) return

        PreferenceManager.getDefaultSharedPreferences(activity)
            .edit()
            .putString(KEY_PALETTE, palette)
            .apply()

        activity.recreate()
    }

    fun enableDynamicColor(context: Context) {
        setDynamicColor(context, true)
    }

    fun setDynamicColor(context: Context, enabled: Boolean) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        // Dynamic Color cannot be enabled for other palettes.
        if (
            enabled &&
            getPalette(context) != PALETTE_MONOCHROME
        ) {
            return
        }

        prefs.edit()
            .putBoolean(KEY_DYNAMIC_COLOR, enabled)
            .apply()
    }

    fun setOledBlack(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(KEY_OLED_BLACK, enabled)
            .apply()
    }

    fun getPalette(context: Context): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        val saved = prefs.getString(KEY_PALETTE, PALETTE_MONOCHROME)
            ?: PALETTE_MONOCHROME

        return if (saved in paletteValues) {
            saved
        } else {
            PALETTE_MONOCHROME
        }
    }

    fun isOledBlackEnabled(context: Context): Boolean {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(KEY_OLED_BLACK, false)
    }

    fun isDynamicColorEnabled(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        return getPalette(context) == PALETTE_MONOCHROME &&
            prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
    }
}
