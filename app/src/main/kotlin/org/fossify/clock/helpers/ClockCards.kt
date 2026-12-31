package org.fossify.clock.helpers

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import org.fossify.commons.extensions.getContrastColor
import org.fossify.clock.theme.shomerLook

internal fun View.applyClockCard() {
    val look = context.shomerLook()
    val density = resources.displayMetrics.density
    val oldPadding = intArrayOf(paddingLeft, paddingTop, paddingRight, paddingBottom)
    background = GradientDrawable().apply {
        cornerRadius = density * 6
        setColor(if (isSelected) look.focusFillSelected else look.card)
    }
    setPadding(oldPadding[0], oldPadding[1], oldPadding[2], oldPadding[3])
}


internal fun TextView.applyClockState(label: Int, active: Boolean) {
    val look = context.shomerLook()
    text = context.getString(label)
    setTextColor(if (active) look.accent.getContrastColor() else look.text)
    background = GradientDrawable().apply {
        cornerRadius = 6 * resources.displayMetrics.density
        setColor(if (active) look.accent else look.chip)
        if (!active) setStroke(resources.displayMetrics.density.toInt().coerceAtLeast(1), look.dim)
    }
}
