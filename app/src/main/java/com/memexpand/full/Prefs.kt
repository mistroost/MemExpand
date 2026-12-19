package com.memexpand.full

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { SYSTEM("跟随系统"), LIGHT("浅色"), DARK("深色") }

enum class Accent(val label: String, val primary: Long, val bright: Long, val deep: Long) {
    BLUE("MIUI 蓝", 0xFF0B82FF, 0xFF3AA0FF, 0xFF0668E8),
    ORANGE("活力橙", 0xFFFF6900, 0xFFFF8F3D, 0xFFFF5A1F),
    GREEN("森林绿", 0xFF00A857, 0xFF2FC776, 0xFF008C48),
    PINK("樱粉", 0xFFFF4D8D, 0xFFFF7DAB, 0xFFE63B7A),
    PURPLE("星紫", 0xFF7C5CFF, 0xFF9E85FF, 0xFF6647E8)
}

enum class FontSizeOpt(val label: String, val scale: Float) {
    NORMAL("标准", 1f),
    LARGE("大", 1.12f),
    XL("特大", 1.24f)
}

enum class ReserveOpt(val label: String, val desc: String, val bytes: Long) {
    TINY("1 MB", "极致占满 · 占用率达到目标值", 1L * 1024 * 1024),
    SMALL("32 MB", "给系统留一点缓冲", 32L * 1024 * 1024),
    MEDIUM("128 MB", "更稳妥", 128L * 1024 * 1024),
    LARGE("512 MB", "最稳妥 · 保留较多系统余量", 512L * 1024 * 1024)
}

enum class TargetOpt(val percent: Int, val label: String, val desc: String) {
    P100(100, "100%（推荐）", "占满全部可用空间，占用率拉满"),
    P98(98, "98%", "占用率 98%，给系统多留一点空间"),
    P95(95, "95%", "占用率 95%，更稳妥"),
    P90(90, "90%", "占用率 90%，保留较多余量")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.BLUE,
    val fontSize: FontSizeOpt = FontSizeOpt.NORMAL,
    val haptics: Boolean = true,
    val sound: Boolean = true,
    val notifications: Boolean = false,
    val keepScreenOn: Boolean = true,
    val longPressConfirm: Boolean = false,
    val autoRefresh: Boolean = true,
    val preflightCheck: Boolean = true,
    val targetPercent: Int = 100,
    val reserve: ReserveOpt = ReserveOpt.TINY,
    val lastSpeedBps: Long = 0L,
    val lastFillReserveBytes: Long = -1L
)

private inline fun <reified T : Enum<T>> enumOr(name: String?, def: T): T {
    if (name == null) return def
    return try {
        enumValueOf<T>(name)
    } catch (e: Exception) {
        def
    }
}

/** Whether the filler file currently brings the storage to the level the user asked for. */
fun isExpandedState(stats: StorageStats, fillBytes: Long, settings: AppSettings): Boolean {
    if (fillBytes <= 0L) return false
    val reserve = maxOf(settings.reserve.bytes, settings.lastFillReserveBytes)
    val nearReserveWindow = stats.freeBytes <= reserve + StorageStats.FULL_THRESHOLD_BYTES
    val reachedTarget = stats.totalBytes > 0L && stats.usedFraction * 100f >= settings.targetPercent - 0.3f
    return nearReserveWindow || reachedTarget
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("memexpand_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val d = AppSettings()
        val target = prefs.getInt("target_percent", d.targetPercent)
        return AppSettings(
            themeMode = enumOr(prefs.getString("theme", null), d.themeMode),
            accent = enumOr(prefs.getString("accent", null), d.accent),
            fontSize = enumOr(prefs.getString("font_size", null), d.fontSize),
            haptics = prefs.getBoolean("haptics", d.haptics),
            sound = prefs.getBoolean("sound", d.sound),
            notifications = prefs.getBoolean("notifications", d.notifications),
            keepScreenOn = prefs.getBoolean("keep_screen_on", d.keepScreenOn),
            longPressConfirm = prefs.getBoolean("long_press_confirm", d.longPressConfirm),
            autoRefresh = prefs.getBoolean("auto_refresh", d.autoRefresh),
            preflightCheck = prefs.getBoolean("preflight_check", d.preflightCheck),
            targetPercent = if (TargetOpt.entries.any { it.percent == target }) target else d.targetPercent,
            reserve = enumOr(prefs.getString("reserve", null), d.reserve),
            lastSpeedBps = prefs.getLong("last_speed", d.lastSpeedBps),
            lastFillReserveBytes = prefs.getLong("last_fill_reserve", d.lastFillReserveBytes)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val new = transform(_settings.value)
        _settings.value = new
        try {
            prefs.edit()
                .putString("theme", new.themeMode.name)
                .putString("accent", new.accent.name)
                .putString("font_size", new.fontSize.name)
                .putBoolean("haptics", new.haptics)
                .putBoolean("sound", new.sound)
                .putBoolean("notifications", new.notifications)
                .putBoolean("keep_screen_on", new.keepScreenOn)
                .putBoolean("long_press_confirm", new.longPressConfirm)
                .putBoolean("auto_refresh", new.autoRefresh)
                .putBoolean("preflight_check", new.preflightCheck)
                .putInt("target_percent", new.targetPercent)
                .putString("reserve", new.reserve.name)
                .putLong("last_speed", new.lastSpeedBps)
                .putLong("last_fill_reserve", new.lastFillReserveBytes)
                .apply()
        } catch (_: Exception) {
        }
    }
}