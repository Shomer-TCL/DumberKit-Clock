package org.fossify.clock.fragments

/** A request follows a timer ID, never an adapter position from a different list. */
internal class TimerTarget {
    data class Request(val id: Int)

    var current: Request? = null
        private set

    fun replace(id: Int) {
        current = if (id > 0) Request(id) else null
    }

    fun clear() {
        current = null
    }

    fun owns(request: Request): Boolean = current === request

    fun position(request: Request, find: (Int) -> Int): Int =
        if (owns(request)) find(request.id) else -1
}
