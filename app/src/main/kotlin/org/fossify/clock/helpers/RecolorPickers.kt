package org.fossify.clock.helpers

import android.annotation.SuppressLint
import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.shawnlin.numberpicker.NumberPicker
import org.fossify.clock.adapters.SelectTimeZonesAdapter
import org.fossify.clock.theme.ShomerTheme
import org.fossify.clock.theme.shomerLook

/** Time columns and the time zone list draw their own colors: the new look for those in an open dialog, values stay. */
@SuppressLint("NotifyDataSetChanged")
fun Activity.recolorPickers() {
    val text = shomerLook().text
    fun visit(view: View) {
        if (view is NumberPicker) {
            view.textColor = text
            view.selectedTextColor = text
            view.dividerColor = text
        } else if (view is RecyclerView) {
            (view.adapter as? SelectTimeZonesAdapter)?.notifyDataSetChanged()
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) visit(view.getChildAt(i))
        }
    }
    ShomerTheme.otherWindows().forEach(::visit)
}
