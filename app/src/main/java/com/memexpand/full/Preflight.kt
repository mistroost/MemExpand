package com.memexpand.full

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager

data class BatteryInfo(
    val percent: Int,          // -1 when unknown
    val charging: Boolean,
    val temperatureC: Float
)

/** Reads the sticky battery broadcast (no permission needed). */
fun readBattery(context: Context): BatteryInfo {
    return try {
        val intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val tempRaw = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        BatteryInfo(percent, charging, tempRaw / 10f)
    } catch (e: Exception) {
        BatteryInfo(-1, false, 0f)
    }
}

data class PreflightInfo(
    val blocking: Boolean,
    val title: String,
    val messages: List<String>
)

/** Pre-expansion environment checks: free space, battery, temperature, power-save mode. */
object Preflight {
    private const val LOW_BATTERY = 20
    private const val HIGH_TEMP_C = 42f

    fun check(context: Context, stats: StorageStats, targetFillBytes: Long): PreflightInfo? {
        // Nothing meaningful left to fill.
        if (targetFillBytes <= 0L) {
            val pct = percentText(stats.usedFraction)
            return PreflightInfo(
                blocking = true,
                title = "无需再次扩容",
                messages = listOf(
                    "当前存储占用率已达 $pct，剩余可用空间 ${formatBytes(stats.freeBytes)} 已在目标与安全余量范围内，无需再次扩容。",
                    "如果想进一步提高占用率，可以在「设置 › 扩容」中调整目标占用率或安全余量。"
                )
            )
        }
        val msgs = ArrayList<String>()
        val b = readBattery(context)
        if (b.percent in 0 until LOW_BATTERY && !b.charging) {
            msgs.add("当前电量仅 ${b.percent}%，扩容过程较耗电，建议连接充电器后再继续。")
        }
        if (b.temperatureC >= HIGH_TEMP_C) {
            msgs.add("电池温度偏高（${String.format(java.util.Locale.US, "%.1f", b.temperatureC)}℃），建议降温后再扩容。")
        }
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm?.isPowerSaveMode == true) {
                msgs.add("当前处于省电模式，扩容过程中可能被系统限制，建议先关闭省电模式。")
            }
        } catch (_: Exception) {
        }
        return if (msgs.isEmpty()) null else PreflightInfo(false, "扩容前提醒", msgs)
    }
}