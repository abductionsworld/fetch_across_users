package com.example.myempty.myfetch

import android.app.Activity
import android.content.Context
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

    /**
     * Applies system night mode (Light, Dark, or Follow System).
     */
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
     * Applies base palette, AMOLED black overlay, and dynamic colors in order.
     */
    fun applyColorPalette(activity: Activity) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)

        // 1. Select base color palette
        val palette = prefs.getString(KEY_PALETTE, PALETTE_MONOCHROME) ?: PALETTE_MONOCHROME
        val styleRes = when (palette) {
            PALETTE_PURPLE -> R.style.Theme_MyFetch_Purple
            PALETTE_GREEN -> R.style.Theme_MyFetch_Green
            PALETTE_BLUE -> R.style.Theme_MyFetch_Blue
            PALETTE_YELLOW -> R.style.Theme_MyFetch_Yellow
            else -> R.style.Theme_MyFetch
        }
        activity.setTheme(styleRes)

        // 2. Override background with pitch black if AMOLED mode is enabled
        val isOledEnabled = prefs.getBoolean(KEY_OLED_BLACK, false)
        if (isOledEnabled) {
            activity.setTheme(R.style.Theme_MyFetch_Amoled)
        }

        // 3. Overlay Material You dynamic colors if enabled and available
        val isDynamicEnabled = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        if (isDynamicEnabled && DynamicColors.isDynamicColorAvailable()) {
            DynamicColors.applyToActivityIfAvailable(activity)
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

    /**
     * Sets a custom color palette and disables Dynamic Color.
     */
    fun setPalette(activity: Activity, palette: String) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
        val editor = prefs.edit().putString(KEY_PALETTE, palette)

        if (palette != PALETTE_MONOCHROME) {
            editor.putBoolean(KEY_DYNAMIC_COLOR, false)
        }
        editor.apply()

        activity.recreate()
    }

    /**
     * Enables Dynamic Color and resets palette to MONOCHROME.
     */
    fun enableDynamicColor(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(KEY_DYNAMIC_COLOR, true)
            .putString(KEY_PALETTE, PALETTE_MONOCHROME)
            .apply()
    }

    fun getPalette(context: Context): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return prefs.getString(KEY_PALETTE, PALETTE_MONOCHROME) ?: PALETTE_MONOCHROME
    }
}
