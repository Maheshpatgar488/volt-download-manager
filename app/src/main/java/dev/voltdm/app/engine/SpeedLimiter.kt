package dev.voltdm.app.engine

import kotlinx.coroutines.delay

/**
 * Shared token-bucket byte rate limiter supporting dynamic runtime updates.
 * A limit <= 0 disables throttling.
 */
class SpeedLimiter(
    @Volatile var limitKbps: Int = 0
) {
    private val lock = Any()
    private var availableTokens: Double = 0.0
    private var lastRefillNanos: Long = System.nanoTime()

    suspend fun consume(bytes: Int) {
        val kbps = limitKbps
        if (kbps <= 0 || bytes <= 0) return

        val bytesPerSec = kbps * 1024.0
        var sleepMs = 0L

        synchronized(lock) {
            val now = System.nanoTime()
            val elapsedSec = ((now - lastRefillNanos).coerceAtLeast(0L)) / 1_000_000_000.0
            lastRefillNanos = now

            availableTokens = (availableTokens + elapsedSec * bytesPerSec)
                .coerceAtMost(bytesPerSec * 0.5)

            availableTokens -= bytes.toDouble()
            if (availableTokens < 0.0) {
                val deficit = -availableTokens
                sleepMs = ((deficit / bytesPerSec) * 1000.0).toLong().coerceIn(1L, 1000L)
            }
        }

        if (sleepMs > 0L) {
            delay(sleepMs)
        }
    }
}
