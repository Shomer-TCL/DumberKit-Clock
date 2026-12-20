package org.fossify.clock.activities

/** An intent owns its own lookups even if Android delivers the same timer ID a second time. */
internal class TimerFinishedSelection {
    class Request(val id: Int)
    class Lookup internal constructor(val request: Request)

    private var lookup: Lookup? = null

    var current: Request? = null
        private set

    fun replace(id: Int): Request = Request(id).also { current = it }

    fun isCurrent(request: Request): Boolean = current === request

    fun beginLookup(request: Request): Lookup = Lookup(request).also { if (isCurrent(request)) lookup = it }

    fun isCurrentLookup(candidate: Lookup): Boolean = isCurrent(candidate.request) && lookup === candidate

    enum class Binding { CONTROL, CLOSE_ONLY }

    fun binding(resolvedId: Int?, mayCloseWhileLoading: Boolean): Binding? = when {
        current == null -> null
        resolvedId != null && current?.id == resolvedId -> Binding.CONTROL
        resolvedId == null && mayCloseWhileLoading -> Binding.CLOSE_ONLY
        else -> null
    }
}
