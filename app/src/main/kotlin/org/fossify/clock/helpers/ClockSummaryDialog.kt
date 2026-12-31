package org.fossify.clock.helpers

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import org.fossify.clock.R
import org.fossify.clock.theme.shomerLook

/** A compact read-only summary, with an actual Shomer card rather than a popup-theme window. */
internal fun Activity.showClockSummaryDialog(title: String, message: String) {
    val look = shomerLook()
    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    val dialog = Dialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val panel = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(look.card)
        }
        setPadding(dp(8), dp(6), dp(8), dp(4))
    }
    panel.addView(TextView(this).apply {
        text = title
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(look.text)
        setPadding(0, 0, 0, dp(4))
    })
    panel.addView(TextView(this).apply {
        text = message
        textSize = 14f
        setTextColor(look.text)
        setPadding(0, 0, 0, dp(4))
    })
    val footer = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setBackgroundColor(look.bar)
    }
    fun footerLabel(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        gravity = Gravity.CENTER
        setTextColor(look.barText)
        layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f)
    }
    footer.addView(footerLabel(""))
    val ok = footerLabel(getString(android.R.string.ok)).apply {
        isFocusable = true
        isClickable = true
        applyDpadFocusHighlight()
        setOnClickListener { dialog.dismiss() }
    }
    footer.addView(ok)
    footer.addView(footerLabel(getString(R.string.dpad_clock_back)).apply {
        isClickable = true
        isFocusable = false
        setOnClickListener { dialog.dismiss() }
    })
    panel.addView(footer)
    dialog.setContentView(panel)
    dialog.setCancelable(true)
    dialog.setOnKeyListener { _, code, event ->
        if (code != KeyEvent.KEYCODE_SOFT_RIGHT) false else {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) dialog.dismiss()
            true
        }
    }
    dialog.show()
    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setLayout((this@showClockSummaryDialog.resources.displayMetrics.widthPixels - dp(8)).coerceAtLeast(dp(120)), WindowManager.LayoutParams.WRAP_CONTENT)
        setGravity(Gravity.BOTTOM)
    }
    ok.requestFocusFromTouch()
}
