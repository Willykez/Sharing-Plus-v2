package com.willyshare.willykez.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = safe / 1024.0
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return String.format(Locale.US, if (value >= 100.0) "%.0f %s" else "%.1f %s", value, units[unitIndex])
}

fun formatSpeed(bytesPerSec: Double): String {
    if (bytesPerSec <= 0.0 || bytesPerSec.isNaN() || bytesPerSec.isInfinite()) return "0.0 MB/s"
    return "${formatBytes(bytesPerSec.toLong())}/s"
}

fun formatSpeedMbNumber(bytesPerSec: Double): String {
    if (bytesPerSec <= 0.0 || bytesPerSec.isNaN() || bytesPerSec.isInfinite()) return "0.0"
    val mb = bytesPerSec / (1024.0 * 1024.0)
    return String.format(Locale.US, if (mb >= 100.0) "%.0f" else "%.1f", mb)
}

fun formatDuration(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return ""
    val h = totalSeconds / 3600L
    val m = (totalSeconds % 3600L) / 60L
    val s = totalSeconds % 60L
    return when {
        h > 0L -> "${h}h ${m}m"
        m > 0L -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

fun etaSeconds(overallBytes: Long, overallTotal: Long, overallSpeed: Double): Long? {
    if (overallSpeed <= 1.0 || overallTotal <= 0L) return null
    val remaining = (overallTotal - overallBytes).coerceAtLeast(0L)
    if (remaining == 0L) return 0L
    return (remaining / overallSpeed).toLong()
}

fun shortSessionId(sessionId: String): String =
    sessionId.take(6).uppercase(Locale.US).ifBlank { "------" }

fun dateBucketLabel(timestampMs: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
    return when {
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Today"
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestampMs))
    }
}

fun formatTimeShort(timestampMs: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
