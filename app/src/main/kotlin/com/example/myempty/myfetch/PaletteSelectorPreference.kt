package com.example.myempty.myfetch

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.Switch
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.preference.PreferenceViewHolder
import com.google.android.material.card.MaterialCardView

class PaletteSelectorPreference @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : Preference(context, attrs) {

    private data class Palette(
        val name: String,
        val value: String,
        val accent: String,
        val background: String
    )

                private val palettes = listOf(
        Palette("Purple", "PURPLE", "#D6BCFA", "#191224"),
        Palette("Blue", "BLUE", "#70A7FF", "#101B32"),
        Palette("Green", "GREEN", "#55E6A5", "#10251C"),
        Palette("Yellow", "YELLOW", "#FFE082", "#1C1B14"),
        Palette("Cyan", "CYAN", "#5CE1E6", "#0D2326"),
        Palette("Orange", "ORANGE", "#FFB37A", "#26160D"),
        Palette("Red", "RED", "#FF8A8A", "#261114"),
        Palette("Rose", "ROSE", "#F4A6C1", "#26121C")
    )



    private val monochrome = Palette(
        "Monochrome",
        "MONOCHROME",
        "#E6E6EB",
        "#333338"
    )

    init {
        layoutResource = R.layout.preference_palette_selector
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val monochromeContainer =
            holder.findViewById(R.id.monochrome_container) as? LinearLayout
                ?: return

        val grid =
            holder.findViewById(R.id.palette_grid) as? GridLayout
                ?: return

        monochromeContainer.removeAllViews()
        grid.removeAllViews()
        grid.columnCount = 2

        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val selected = ThemeManager.getPalette(context)

        val monoCard = createMonochromeCard(
            monochrome,
            selected == ThemeManager.PALETTE_MONOCHROME,
            prefs.getBoolean(ThemeManager.KEY_DYNAMIC_COLOR, false) &&
                selected == ThemeManager.PALETTE_MONOCHROME
        )

        monochromeContainer.addView(
            monoCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
        )

        palettes.forEachIndexed { index, palette ->
            val isSelected = selected == palette.value
            val accent = Color.parseColor(palette.accent)

            val card = MaterialCardView(context).apply {
                radius = dp(14).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(
                    resolveColor(com.google.android.material.R.attr.colorSurface)
                )
                strokeWidth = dp(if (isSelected) 2 else 1)
                strokeColor = if (isSelected) {
                    accent
                } else {
                    resolveColor(com.google.android.material.R.attr.colorOutline)
                }
                isClickable = true
                isFocusable = true
            }

            val content = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(13), dp(12), dp(13))
            }

            val radio = RadioButton(context).apply {
                text = palette.name
                textSize = 14f
                isChecked = isSelected
                isClickable = false
                isFocusable = false
                ControlStyle.applyRadioButton(this)
                setTextColor(resolveColor(android.R.attr.textColorPrimary))
                setPadding(0, 0, 0, 0)
            }

            val colorRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(9), 0, 0)
            }

            val backgroundSwatch = View(context).apply {
                background = roundedColor(palette.background)
                layoutParams = LinearLayout.LayoutParams(
                    dp(25),
                    dp(25)
                ).apply {
                    marginEnd = dp(8)
                }
            }

            val accentSwatch = View(context).apply {
                background = roundedColor(palette.accent)
                layoutParams = LinearLayout.LayoutParams(
                    dp(25),
                    dp(25)
                )
            }

            colorRow.addView(backgroundSwatch)
            colorRow.addView(accentSwatch)

            content.addView(radio)
            content.addView(colorRow)
            card.addView(content)

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(94)
                columnSpec = GridLayout.spec(index % 2, 1f)
                rowSpec = GridLayout.spec(index / 2)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }

            grid.addView(card, params)

            card.setOnClickListener {
                selectPalette(palette.value, prefs)
            }
        }
    }

    private fun createMonochromeCard(
        palette: Palette,
        isSelected: Boolean,
        dynamicEnabled: Boolean
    ): MaterialCardView {

        val accent = Color.parseColor(palette.accent)

        val card = MaterialCardView(context).apply {
            radius = dp(14).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(
                resolveColor(com.google.android.material.R.attr.colorSurface)
            )
            strokeWidth = dp(if (isSelected) 2 else 1)
            strokeColor = if (isSelected) {
                accent
            } else {
                resolveColor(com.google.android.material.R.attr.colorOutline)
            }
            isClickable = true
            isFocusable = true
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        val radio = RadioButton(context).apply {
            text = palette.name
            textSize = 15f
            isChecked = isSelected
            isClickable = false
            isFocusable = false
            ControlStyle.applyRadioButton(this)
            setTextColor(resolveColor(android.R.attr.textColorPrimary))
            setPadding(0, 0, 0, 0)
        }

        val subtitle = TextView(context).apply {
            text = "Default theme"
            textSize = 12f
            setTextColor(resolveColor(android.R.attr.textColorSecondary))
            setPadding(dp(34), 0, 0, dp(10))
        }

        val divider = View(context).apply {
            setBackgroundColor(
                resolveColor(com.google.android.material.R.attr.colorOutline)
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            )
        }

        val dynamicRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), 0, 0)
        }

        val dynamicText = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val dynamicTitle = TextView(context).apply {
            text = "Dynamic Color"
            textSize = 14f
            setTextColor(resolveColor(android.R.attr.textColorPrimary))
        }

        val dynamicSummary = TextView(context).apply {
            text = "Use colors from your system wallpaper"
            textSize = 11f
            setTextColor(resolveColor(android.R.attr.textColorSecondary))
        }

        dynamicText.addView(dynamicTitle)
        dynamicText.addView(dynamicSummary)

        val dynamicSwitch = Switch(context).apply {
    isChecked = dynamicEnabled
    isEnabled = isSelected

    thumbTintList = android.content.res.ColorStateList.valueOf(
        resolveColor(androidx.appcompat.R.attr.colorPrimary)
    )

    trackTintList = android.content.res.ColorStateList.valueOf(
        resolveColor(R.attr.appTextSecondary)
    )
}

        dynamicRow.addView(
            dynamicText,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        dynamicRow.addView(dynamicSwitch)

        content.addView(radio)
        content.addView(subtitle)
        content.addView(divider)
        content.addView(dynamicRow)

        card.addView(content)

        card.setOnClickListener {
            selectPalette(
                ThemeManager.PALETTE_MONOCHROME,
                PreferenceManager.getDefaultSharedPreferences(context)
            )
        }

        dynamicSwitch.setOnCheckedChangeListener { _, checked ->
            if (!isSelected) {
                dynamicSwitch.isChecked = false
                return@setOnCheckedChangeListener
            }

            PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(ThemeManager.KEY_DYNAMIC_COLOR, checked)
                .apply()
        }

        return card
    }

    private fun selectPalette(
        value: String,
        prefs: android.content.SharedPreferences
    ) {
        val editor = prefs.edit()
            .putString(ThemeManager.KEY_PALETTE, value)

        if (value != ThemeManager.PALETTE_MONOCHROME) {
            editor.putBoolean(ThemeManager.KEY_DYNAMIC_COLOR, false)
        }

        editor.apply()
    }

    private fun roundedColor(hex: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hex))
            cornerRadius = dp(6).toFloat()
        }
    }

    private fun resolveColor(attribute: Int): Int {
        val value = TypedValue()
        context.theme.resolveAttribute(attribute, value, true)

        return if (value.resourceId != 0) {
            context.getColor(value.resourceId)
        } else {
            value.data
        }
    }

    private fun dp(value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }
}
