package org.fossify.clock.services

/** Apply gain to the alarm's own player, never to the device's shared alarm-volume setting. */
internal fun alarmPlayerGain(elapsedMillis: Long, gradual: Boolean): Float {
    if (!gradual) return 1f
    val progress = elapsedMillis.coerceIn(0L, 12_000L).toFloat() / 12_000f
    return 0.12f + (0.88f * progress)
}

/** A partially initialized resource must be released even when a later setup step fails. */
internal fun <T> startPlaybackResource(create: () -> T, start: (T) -> Unit, release: (T) -> Unit): T? {
    val player = try { create() } catch (_: Exception) { return null }
    return try {
        start(player)
        player
    } catch (_: Exception) {
        runCatching { release(player) }
        null
    }
}
