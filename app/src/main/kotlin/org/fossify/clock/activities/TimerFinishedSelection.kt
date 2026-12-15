package org.fossify.clock.activities

/** An intent owns its own lookups even if Android delivers the same timer ID a second time. */
internal class TimerFinishedSelection {
    class Request(val id: Int)

    var current: Request? = null
        private set

    fun replace(id: Int): Request = Request(id).also { current = it }

    fun isCurrent(request: Request): Boolean = current === request

    enum class Binding { CONTROL, CLOSE_ONLY }

    fun binding(resolvedId: Int?, mayCloseWhileLoading: Boolean): Binding? = when {
        current == null -> null
        resolvedId != null && current?.id == resolvedId -> Binding.CONTROL
        resolvedId == null && mayCloseWhileLoading -> Binding.CLOSE_ONLY
        else -> null
    }
}
