package com.memexpand.full

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Format a byte count the way MIUI does: 36.25 GB / 512.0 MB / 64 KB. */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val tb = bytes / (1024.0 * 1024.0 * 1024.0 * 1024.0)
    if (tb >= 1.0) return String.format(Locale.US, "%.2f TB", tb)
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    if (gb >= 1.0) return String.format(Locale.US, "%.2f GB", gb)
    val mb = bytes / (1024.0 * 1024.0)
    if (mb >= 1.0) return String.format(Locale.US, "%.1f MB", mb)
    val kb = bytes / 1024.0
    if (kb >= 1.0) return String.format(Locale.US, "%.0f KB", kb)
    return "$bytes B"
}

/** Percentage text; anything at or above 99.9% is shown as a clean 100%. */
fun percentText(fraction: Float): String =
    if (fraction >= 0.999f) "100%" else String.format(Locale.US, "%.1f%%", fraction * 100f)

fun formatSpeed(bytesPerSec: Long): String =
    if (bytesPerSec <= 0L) "" else formatBytes(bytesPerSec) + "/s"

/** 45 秒 / 3 分 20 秒 / 1 小时 5 分 */
fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0 秒"
    val totalSec = ms / 1000.0
    return when {
        totalSec < 1.0 -> "不到 1 秒"
        totalSec < 60.0 -> String.format(Locale.US, "%.0f 秒", totalSec)
        totalSec < 3600.0 -> {
            val m = (totalSec / 60.0).toInt()
            val s = (totalSec % 60.0).toInt()
            if (s == 0) "$m 分钟" else "$m 分 $s 秒"
        }
        else -> {
            val h = (totalSec / 3600.0).toInt()
            val m = ((totalSec % 3600.0) / 60.0).toInt()
            if (m == 0) "$h 小时" else "$h 小时 $m 分"
        }
    }
}

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA).format(Date(millis))

fun formatFullDateTime(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(millis))
