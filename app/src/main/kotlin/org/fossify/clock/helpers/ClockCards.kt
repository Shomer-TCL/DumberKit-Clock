package org.fossify.clock.helpers

import android.graphics.drawable.GradientDrawable
import android.view.View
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
