package com.fetchacross.users

import android.view.View

/**
 * A drop-in replacement for setOnClickListener that automatically respects 
 * the global haptic feedback preference.
 */
fun View.setOnHapticClickListener(action: (View) -> Unit) {
    setOnClickListener { view ->
        HapticUtils.performHaptic(view)
        action(view)
    }
}
