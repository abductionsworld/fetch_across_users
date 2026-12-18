
package com.example.myempty.myfetch

import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.util.TypedValue
import android.widget.RadioButton

object ControlStyle {

    private fun resolveColor(view: android.view.View, attribute: Int): Int {
        val value = TypedValue()
        view.context.theme.resolveAttribute(attribute, value, true)

        return if (value.resourceId != 0) {
            view.context.getColor(value.resourceId)
        } else {
            value.data
        }
    }

    fun applyRadioButton(view: RadioButton) {
        val checked = intArrayOf(android.R.attr.state_checked)
        val unchecked = intArrayOf()

        val accent = resolveColor(view, R.attr.appAccentColor)
        val neutral = resolveColor(view, android.R.attr.colorControlNormal)

        view.buttonTintList = ColorStateList(
            arrayOf(checked, unchecked),
            intArrayOf(accent, neutral)
        )

        view.buttonTintMode = PorterDuff.Mode.SRC_IN
    }
}
