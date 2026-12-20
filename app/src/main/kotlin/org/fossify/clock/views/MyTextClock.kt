package org.fossify.clock.views

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.AttributeSet
import android.widget.TextClock
import androidx.annotation.AttrRes
import org.fossify.clock.extensions.config
import org.fossify.clock.helpers.dayPeriodSuffixStart
import org.fossify.clock.helpers.hasDayPeriodPattern
import org.fossify.commons.extensions.applyFontToTextView
import java.text.DateFormatSymbols

private const val AM_PM_SCALE = 0.4f

class MyTextClock @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    @AttrRes defStyleAttr: Int = android.R.attr.textViewStyle,
) : TextClock(context, attrs, defStyleAttr) {

    init {
        if (!isInEditMode) context.applyFontToTextView(this)
    }

    private var symbolsLocale: java.util.Locale? = null
    private var amPmStrings: Array<String> = emptyArray()

    private var reenter = false

    override fun setText(text: CharSequence?, type: BufferType?) {
        if (reenter) {
            super.setText(text, type)
            return
        }

        if (context.config.use24HourFormat || text.isNullOrEmpty() || !hasDayPeriodPattern(format12Hour)) {
            super.setText(text, type)
            return
        }
        val locale = resources.configuration.locales[0]
        if (symbolsLocale != locale) {
            symbolsLocale = locale
            amPmStrings = DateFormatSymbols.getInstance(locale).amPmStrings
        }

        val full = text.toString()
        val position = amPmStrings.mapNotNull { dayPeriodSuffixStart(full, it) }.minOrNull()
        if (position != null) {
            val spannable = SpannableString(text)
            spannable.setSpan(
                RelativeSizeSpan(AM_PM_SCALE),
                position,
                full.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )

            reenter = true

            try {
                super.setText(spannable, type ?: BufferType.SPANNABLE)
            } finally {
                reenter = false
            }
        } else {
            super.setText(text, type)
        }
    }
}
