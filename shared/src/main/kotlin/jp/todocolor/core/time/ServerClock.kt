package jp.todocolor.core.time

/**
 * Wall-clock time corrected by Google's server clock. Settings from two devices are merged by
 * timestamp, so a phone running a few minutes fast must not win every conflict.
 */
object ServerClock {
    @Volatile
    private var offsetMs = 0L

    fun now(): Long = System.currentTimeMillis() + offsetMs

    /** Called with the `Date` header of each Google response (second precision). */
    fun observe(serverMillis: Long, localMillis: Long = System.currentTimeMillis()) {
        val measured = serverMillis - localMillis
        // The header is truncated to the second; ignore jitter below that.
        if (kotlin.math.abs(measured - offsetMs) > 1_000) offsetMs = measured
    }
}
