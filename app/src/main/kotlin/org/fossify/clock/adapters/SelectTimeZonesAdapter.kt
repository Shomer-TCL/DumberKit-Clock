package org.fossify.clock.adapters

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.databinding.ItemAddTimeZoneBinding
import org.fossify.clock.extensions.config
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.selectedTimeZoneIds
import org.fossify.clock.models.MyTimeZone
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor

class SelectTimeZonesAdapter(val activity: SimpleActivity, val timeZones: ArrayList<MyTimeZone>) : RecyclerView.Adapter<SelectTimeZonesAdapter.ViewHolder>() {
    private val config = activity.config
    private val textColor get() = activity.getProperTextColor()
    private val backgroundColor get() = activity.getProperBackgroundColor()
    private val primaryColor get() = activity.getProperPrimaryColor()
    var selectedKeys = HashSet<Int>()

    init {
        val selectedTimeZones = selectedTimeZoneIds(config.selectedTimeZones)
        setHasStableIds(true)
        timeZones.forEach { myTimeZone ->
            if (myTimeZone.id in selectedTimeZones) {
                selectedKeys.add(myTimeZone.id)
            }
        }
    }

    private fun toggleItemSelection(select: Boolean, pos: Int) {
        val itemKey = timeZones.getOrNull(pos)?.id ?: return

        if (select) {
            selectedKeys.add(itemKey)
        } else {
            selectedKeys.remove(itemKey)
        }

        notifyItemChanged(pos)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(ItemAddTimeZoneBinding.inflate(activity.layoutInflater, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bindView(timeZones[position], textColor, primaryColor, backgroundColor)
    }

    override fun getItemCount() = timeZones.size

    override fun getItemId(position: Int) = timeZones[position].id.toLong()

    inner class ViewHolder(private val binding: ItemAddTimeZoneBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bindView(myTimeZone: MyTimeZone, textColor: Int, primaryColor: Int, backgroundColor: Int): View {
            val isSelected = selectedKeys.contains(myTimeZone.id)
            binding.apply {
                addTimeZoneCheckbox.isChecked = isSelected
                addTimeZoneTitle.text = myTimeZone.title
                addTimeZoneTitle.setTextColor(textColor)

                addTimeZoneCheckbox.setColors(textColor, primaryColor, backgroundColor)
                addTimeZoneHolder.applyDpadFocusHighlight()
                addTimeZoneHolder.setOnClickListener {
                    viewClicked(myTimeZone)
                }
            }

            return itemView
        }

        private fun viewClicked(myTimeZone: MyTimeZone) {
            val pos = bindingAdapterPosition
            if (timeZones.getOrNull(pos)?.id != myTimeZone.id) return
            toggleItemSelection(myTimeZone.id !in selectedKeys, pos)
        }
    }
}
