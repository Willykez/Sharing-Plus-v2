package com.willyshare.willykez.net.protocol

import kotlin.math.max

/**
 * Exponentially-smoothed rolling throughput tracker that avoids wild UI spikes and
 * records recent MB/s samples for the live transfer sparkline chart.
 */
class SpeedTracker(private val maxSamples: Int = 36, private val sampleIntervalMs: Long = 280L) {
    private var lastBytes = 0L
    private var lastSampleTimeMs = 0L
    private var smoothedBytesPerSec = 0.0
    private var peakBytesPerSec = 0.0
    private val samples = ArrayDeque<Float>()

    @Synchronized
    fun reset(initialBytes: Long = 0L) {
        val now = System.currentTimeMillis()
        lastBytes = initialBytes
        lastSampleTimeMs = now
        smoothedBytesPerSec = 0.0
        peakBytesPerSec = 0.0
        samples.clear()
    }

    @Synchronized
    fun record(totalTransferredBytes: Long, force: Boolean = false): Snapshot {
        val now = System.currentTimeMillis()
        if (lastSampleTimeMs == 0L) {
            lastBytes = totalTransferredBytes
            lastSampleTimeMs = now
            return Snapshot(smoothedBytesPerSec, peakBytesPerSec, samples.toList())
        }
        val elapsedMs = now - lastSampleTimeMs
        if (!force && elapsedMs < sampleIntervalMs) {
            return Snapshot(smoothedBytesPerSec, peakBytesPerSec, samples.toList())
        }
        val deltaBytes = (totalTransferredBytes - lastBytes).coerceAtLeast(0L)
        if (elapsedMs > 0L) {
            val instant = deltaBytes.toDouble() / (elapsedMs / 1000.0)
            smoothedBytesPerSec = if (smoothedBytesPerSec <= 0.0) {
                instant
            } else {
                // Balanced EMA: responsive to real changes, calm against single-chunk jitter.
                smoothedBytesPerSec * 0.62 + instant * 0.38
            }
            peakBytesPerSec = max(peakBytesPerSec, smoothedBytesPerSec)
            val mbPerSec = (smoothedBytesPerSec / (1024.0 * 1024.0)).toFloat().coerceAtLeast(0f)
            if (samples.size >= maxSamples) samples.removeFirst()
            samples.addLast(mbPerSec)
        }
        lastBytes = totalTransferredBytes
        lastSampleTimeMs = now
        return Snapshot(smoothedBytesPerSec, peakBytesPerSec, samples.toList())
    }

    data class Snapshot(
        val currentBytesPerSec: Double,
        val peakBytesPerSec: Double,
        val samplesMbPerSec: List<Float>,
    )
}
