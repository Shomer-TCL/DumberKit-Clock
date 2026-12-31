package org.fossify.clock.adapters

import android.annotation.SuppressLint
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import org.fossify.clock.R
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.databinding.ItemTimeZoneBinding
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.getFormattedDate
import org.fossify.clock.extensions.getFormattedTime
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.helpers.WorldClockDisplaySnapshot
import org.fossify.clock.models.MyTimeZone
import org.fossify.commons.adapters.MyRecyclerViewAdapter
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.views.MyRecyclerView
import java.util.Calendar
import java.util.TimeZone

class TimeZonesAdapter(activity: SimpleActivity, var timeZones: ArrayList<MyTimeZone>, recyclerView: MyRecyclerView, itemClick: (Any) -> Unit) :
    MyRecyclerViewAdapter(activity, recyclerView, itemClick) {

    private object ClockTimePayload

    private var display = WorldClockDisplaySnapshot(System.currentTimeMillis(), TimeZone.getDefault())

    init {
        setHasStableIds(true)
        setupDragListener(true)
    }

    override fun getActionMenuId() = R.menu.cab_timezones

    override fun prepareActionMode(menu: Menu) {}

    override fun actionItemPressed(id: Int) {
        if (selectedKeys.isEmpty()) {
            return
        }

        when (id) {
            R.id.cab_delete -> deleteItems()
        }
    }

    override fun getSelectableItemCount() = timeZones.size

    override fun getIsItemSelectable(position: Int) = true

    override fun getItemSelectionKey(position: Int) = timeZones.getOrNull(position)?.id

    override fun getItemKeyPosition(key: Int) = timeZones.indexOfFirst { it.id == key }

    override fun onActionModeCreated() {}

    override fun onActionModeDestroyed() {}

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return createViewHolder(ItemTimeZoneBinding.inflate(layoutInflater, parent, false).root)
    }

    override fun onBindViewHolder(holder: MyRecyclerViewAdapter.ViewHolder, position: Int) {
        val timeZone = timeZones[position]
        holder.bindView(timeZone, true, false) { itemView, layoutPosition ->
            setupView(itemView, timeZone)
        }
        bindViewHolder(holder)

        // keypad: OK renames the time zone, holding OK shows rename / delete (no touch selection mode); deleting is
        // in the Menu too
        holder.itemView.setOnLongClickListener {
            val current = timeZones.getOrNull(holder.bindingAdapterPosition)
            if (current?.id != timeZone.id) false else {
                onHoldOk(holder.itemView, current)
                true
            }
        }
    }

    override fun onBindViewHolder(holder: MyRecyclerViewAdapter.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it === ClockTimePayload }) {
            updateClockText(ItemTimeZoneBinding.bind(holder.itemView), timeZones[position])
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    override fun getItemId(position: Int) = timeZones[position].id.toLong()

    /** Holding OK on a time zone, set by the screen (rename / delete). */
    var onHoldOk: (View, MyTimeZone) -> Unit = { _, _ -> }

    fun deleteTimeZone(zoneId: Int): Int? {
        val position = timeZones.indexOfFirst { it.id == zoneId }
        if (position < 0) return null
        timeZones.removeAt(position)
        notifyItemRemoved(position)
        activity.config.selectedTimeZones = activity.config.selectedTimeZones.filterNot { it.toIntOrNull() == zoneId }.toHashSet()
        if (timeZones.isEmpty()) recyclerView.beGone()
        return position
    }

    override fun getItemCount() = timeZones.size

    @SuppressLint("NotifyDataSetChanged")
    fun updateItems(newItems: ArrayList<MyTimeZone>) {
        timeZones = newItems
        notifyDataSetChanged()
        finishActMode()
    }

    fun updateTimes(snapshot: WorldClockDisplaySnapshot) {
        display = snapshot
        if (timeZones.isNotEmpty()) notifyItemRangeChanged(0, timeZones.size, ClockTimePayload)
    }

    private fun deleteItems() {
        val timeZonesToRemove = ArrayList<MyTimeZone>(selectedKeys.size)
        val timeZoneIDsToRemove = ArrayList<String>(selectedKeys.size)
        val positions = getSelectedItemPositions()
        getSelectedItems().forEach {
            timeZonesToRemove.add(it)
            timeZoneIDsToRemove.add(it.id.toString())
        }

        timeZones.removeAll(timeZonesToRemove)
        removeSelectedItems(positions)

        val selectedTimeZones = activity.config.selectedTimeZones
        val newTimeZones = selectedTimeZones.filter { !timeZoneIDsToRemove.contains(it) }.toHashSet()
        activity.config.selectedTimeZones = newTimeZones
    }

    private fun getSelectedItems() = timeZones.filter { selectedKeys.contains(it.id) }

    private fun setupView(view: View, timeZone: MyTimeZone) {
        ItemTimeZoneBinding.bind(view).apply {
            timeZoneFrame.isSelected = selectedKeys.contains(timeZone.id)
            timeZoneFrame.applyClockCard()
            timeZoneFrame.applyDpadFocusHighlight()
            timeZoneTitle.text = timeZone.title
            timeZoneTitle.setTextColor(textColor)
            timeZoneTime.setTextColor(textColor)
            timeZoneDate.setTextColor(textColor)
            updateClockText(this, timeZone)
        }
    }

    private fun updateClockText(binding: ItemTimeZoneBinding, timeZone: MyTimeZone) {
        val zone = TimeZone.getTimeZone(timeZone.zoneName)
        val snapshot = display
        binding.timeZoneTime.text = activity.getFormattedTime(snapshot.secondsOfDay(zone), false, false)
        if (snapshot.needsDateBadge(zone)) {
            binding.timeZoneDate.beVisible()
            val calendar = Calendar.getInstance(zone).apply { timeInMillis = snapshot.epochMs }
            binding.timeZoneDate.text = activity.getFormattedDate(calendar)
        } else {
            binding.timeZoneDate.beGone()
        }
    }
}
