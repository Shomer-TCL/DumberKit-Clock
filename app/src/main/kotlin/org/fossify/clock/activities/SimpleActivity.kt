package org.fossify.clock.activities

import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewTreeObserver
import android.widget.EditText
import org.fossify.clock.R
import org.fossify.clock.dpad.OkHold
import org.fossify.clock.dpad.enclosingPage
import org.fossify.clock.dpad.pageStep
import org.fossify.clock.helpers.REPOSITORY_NAME
import org.fossify.commons.activities.BaseSimpleActivity

open class SimpleActivity : BaseSimpleActivity() {
    /**
     * True for a screen of rows on a scrolling page: OK clicks on release, a held OK runs the focused row's long-click
     * once, and Up/Down move one row (or scroll one step where the next row is far off). The alarm and timer alerts
     * give the keys their own meaning and keep it false.
     */
    protected open val dpadRows = false
    private val okHold = OkHold()
    private var softRightDownTime = -1L
    private val cancelOkOnFocusChange = ViewTreeObserver.OnGlobalFocusChangeListener { old, new ->
        if (old !== new) okHold.cancel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // before the content: Android 8 and 9 have no pre-create callback
        org.fossify.clock.helpers.TclMenuBar.beforeContent(this)
        super.onCreate(savedInstanceState)
        if (dpadRows) window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener(cancelOkOnFocusChange)
    }

    override fun onDestroy() {
        if (dpadRows) window.decorView.viewTreeObserver.removeOnGlobalFocusChangeListener(cancelOkOnFocusChange)
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        if (!hasFocus) {
            okHold.cancel()
            softRightDownTime = -1L
        }
        super.onWindowFocusChanged(hasFocus)
    }

    protected fun interruptOkHoldForOtherKey(event: KeyEvent) = okHold.interruptForOtherKey(event)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // The right soft key is Back, acted on its own release like Back
        if (event.keyCode == KeyEvent.KEYCODE_SOFT_RIGHT) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                    softRightDownTime = if (event.isCanceled) -1L else event.downTime
                }
                KeyEvent.ACTION_UP -> {
                    val pressed = softRightDownTime == event.downTime && !event.isCanceled
                    softRightDownTime = -1L
                    if (pressed && hasWindowFocus()) onBackPressedDispatcher.onBackPressed()
                }
            }
            return true
        }
        if (dpadRows) {
            interruptOkHoldForOtherKey(event)
            val focused = currentFocus
            if (okHold.handle(event, focused)) {
                return true
            }
            if (focused != null && focused !is EditText) {
                if (focused.enclosingPage()?.pageStep(event) == true) {
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun getAppIconIDs() = arrayListOf(
        R.mipmap.ic_launcher_red,
        R.mipmap.ic_launcher_pink,
        R.mipmap.ic_launcher_purple,
        R.mipmap.ic_launcher_deep_purple,
        R.mipmap.ic_launcher_indigo,
        R.mipmap.ic_launcher_blue,
        R.mipmap.ic_launcher_light_blue,
        R.mipmap.ic_launcher_cyan,
        R.mipmap.ic_launcher_teal,
        R.mipmap.ic_launcher,
        R.mipmap.ic_launcher_light_green,
        R.mipmap.ic_launcher_lime,
        R.mipmap.ic_launcher_yellow,
        R.mipmap.ic_launcher_amber,
        R.mipmap.ic_launcher_orange,
        R.mipmap.ic_launcher_deep_orange,
        R.mipmap.ic_launcher_brown,
        R.mipmap.ic_launcher_blue_grey,
        R.mipmap.ic_launcher_grey_black
    )

    override fun getAppLauncherName() = getString(R.string.app_launcher_name)

    override fun getRepositoryName() = REPOSITORY_NAME
}
