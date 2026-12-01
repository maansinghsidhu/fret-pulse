package io.appfactory.fretpulse.domain.metronome

import kotlin.math.roundToInt

/**
 * Rolling-average tap-tempo estimator with automatic stale-gap reset.
 */
class TapTempoTracker(private val maxHistory: Int = 6, private val staleTimeoutMs: Long = 2_400L) {
    private val tapTimestamps = ArrayDeque<Long>()

    fun recordTap(nowMs: Long): Int? {
        val last = tapTimestamps.lastOrNull()
        if (last != null && nowMs - last > staleTimeoutMs) {
            tapTimestamps.clear()
        }
        val validTap = last == null || nowMs > last
        if (validTap) {
            tapTimestamps.addLast(nowMs)
            while (tapTimestamps.size > maxHistory) {
                tapTimestamps.removeFirst()
            }
        }
        var bpmResult: Int? = null
        if (validTap && tapTimestamps.size >= 2) {
            var sumIntervals = 0L
            val items = tapTimestamps.toList()
            for (i in 1 until items.size) {
                sumIntervals += items[i] - items[i - 1]
            }
            val avgIntervalMs = sumIntervals.toDouble() / (items.size - 1)
            if (avgIntervalMs > 0.0) {
                bpmResult = (60_000.0 / avgIntervalMs).roundToInt().coerceIn(20, 320)
            }
        }
        return bpmResult
    }

    fun tapCount(): Int = tapTimestamps.size

    fun reset() {
        tapTimestamps.clear()
    }

    companion object {
        fun tempoMarking(bpm: Int): String = when {
            bpm < 45 -> "Grave"
            bpm < 60 -> "Largo"
            bpm < 72 -> "Adagio"
            bpm < 92 -> "Andante"
            bpm < 112 -> "Moderato"
            bpm < 136 -> "Allegro"
            bpm < 168 -> "Vivace"
            else -> "Presto"
        }
    }
}
