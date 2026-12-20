package org.fossify.clock.dialogs

/** One dialog's focus retries stop when the user takes over or a newer request replaces them. */
internal class TimeZoneFocusRequests {
    class Request
    private var current: Request? = null

    fun begin(): Request = Request().also { current = it }
    fun cancel() { current = null }
    fun isCurrent(request: Request): Boolean = current === request
}
