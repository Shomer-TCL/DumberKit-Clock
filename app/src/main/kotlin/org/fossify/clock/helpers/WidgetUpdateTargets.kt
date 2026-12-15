package org.fossify.clock.helpers

/** Process-local ownership for pending digital-widget summary reads. */
internal class WidgetUpdateTargets {
    private val current = mutableMapOf<Int, Any>()

    fun begin(requested: IntArray, installed: IntArray): Map<Int, Any> {
        val available = installed.toSet()
        return requested.filter { it > 0 && it in available }.distinct().associateWith { id ->
            Any().also { current[id] = it }
        }
    }

    fun shouldPublish(id: Int, ticket: Any, installed: IntArray): Boolean =
        current.remove(id, ticket) && id in installed
}
