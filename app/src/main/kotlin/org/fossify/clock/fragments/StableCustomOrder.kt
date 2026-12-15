package org.fossify.clock.fragments

/** Invalid, repeated and removed IDs in saved order are ignored, not treated as stable rows. */
internal fun <T> stableCustomOrder(rows: List<T>, saved: String, id: (T) -> Int?): List<T> {
    val byId = rows.mapNotNull { row -> id(row)?.let { it to row } }.toMap()
    val selected = saved.split(',').mapNotNull { it.trim().toIntOrNull() }.distinct().mapNotNull { byId[it] }
    val shown = selected.mapNotNull(id).toHashSet()
    return selected + rows.filter { id(it) !in shown }
}
