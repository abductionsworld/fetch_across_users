package com.example.myempty.myfetch

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager

abstract class BaseActivity : AppCompatActivity() {

    private var lastThemeSignature = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyColorPalette(this)
        ThemeManager.applyThemeMode(this)
        super.onCreate(savedInstanceState)
        lastThemeSignature = getThemeSignature()
    }

    override fun onResume() {
        super.onResume()
        val currentSignature = getThemeSignature()
        if (lastThemeSignature != currentSignature) {
            lastThemeSignature = currentSignature
            recreate()
            overridePendingTransition(0, 0)
        }
    }

    private fun getThemeSignature(): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        return "${prefs.getString(ThemeManager.KEY_THEME_MODE, ThemeManager.MODE_SYSTEM)}_" +
               "${prefs.getString(ThemeManager.KEY_PALETTE, ThemeManager.PALETTE_MONOCHROME)}_" +
               "${prefs.getBoolean(ThemeManager.KEY_DYNAMIC_COLOR, true)}_" +
               "${prefs.getBoolean(ThemeManager.KEY_OLED_BLACK, false)}_" +
               "${prefs.getBoolean("pref_classic_radio_ui", false)}"
    }
}
