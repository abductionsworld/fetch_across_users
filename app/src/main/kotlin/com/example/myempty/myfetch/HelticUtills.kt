package com.example.myempty.myfetch

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import androidx.preference.PreferenceManager

object HapticUtils {
    fun performHaptic(view: View?) {
        if (view == null) return
        try {
            val context = view.context.applicationContext ?: view.context
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val isEnabled = prefs.getBoolean("pref_haptic_feedback", true)
            if (!isEnabled) return

            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            vibrator?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    it.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    it.vibrate(35)
                }
            }
        } catch (_: Exception) {
            // Failsafe to guarantee it never crashes the app if vibration service is unavailable
        }
    }
}
