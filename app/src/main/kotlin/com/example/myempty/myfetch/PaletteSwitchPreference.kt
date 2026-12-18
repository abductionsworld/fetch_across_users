
package com.example.myempty.myfetch

import android.content.Context
import android.util.AttributeSet
import android.widget.Switch
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

class PaletteSwitchPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : Preference(context, attrs) {

    private var checked = false

    init {
        layoutResource = R.layout.preference_native_switch
        isSelectable = true
    }

    override fun onSetInitialValue(defaultValue: Any?) {
        checked = getPersistedBoolean(defaultValue as? Boolean ?: false)
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val switch = holder.findViewById(
            R.id.nativePreferenceSwitch
        ) as? Switch ?: return

        switch.setOnCheckedChangeListener(null)
        switch.isChecked = checked
        switch.isEnabled = isEnabled

        switch.setOnCheckedChangeListener { _, isChecked ->
            setChecked(isChecked)
        }
    }

    private fun setChecked(value: Boolean) {
        if (checked == value) return
        if (!callChangeListener(value)) return

        checked = value
        persistBoolean(value)
        notifyChanged()
    }

    override fun onClick() {
        if (isEnabled) {
            setChecked(!checked)
        }
    }
}
