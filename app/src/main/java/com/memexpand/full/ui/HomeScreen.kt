package com.memexpand.full.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memexpand.full.AppSettings
import com.memexpand.full.Phase
import com.memexpand.full.StorageManager
import com.memexpand.full.UiState
import com.memexpand.full.formatBytes
import com.memexpand.full.formatDuration
import com.memexpand.full.formatSpeed
import com.memexpand.full.isExpandedState
import com.memexpand.full.percentText
import kotlinx.coroutines.delay

private val SCAN_STEPS = listOf("正在读取存储分区…", "正在计算可用空间…", "正在分析可扩容空间…")

@Composable
fun HomeScreen(
    ui: UiState,
    settings: AppSettings,
    onScan: () -> Unit,
    onCancelExpand: () -> Unit,
    onRelease: () -> Unit,
    onRefresh: () -> Unit,
    onShowUninstallInfo: () -> Unit
) {
    val c = MiTheme.colors
    val stats = ui.stats
    val expanded = isExpandedState(stats, ui.fillBytes, settings)
    val planFill = StorageManager.computeFillTarget(stats, settings.targetPercent, settings.reserve.bytes)
    val estSpeed = if (settings.lastSpeedBps > 0L) settings.lastSpeedBps else 300L * 1024 * 1024
    val etaMs = if (estSpeed > 0L) planFill * 1000L / estSpeed else 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        HomeHeader(ui, onRefresh)
        Spacer(Modifier.height(16.dp))
        HeroCard(ui, expanded)
        Spacer(Modifier.height(12.dp))
        ProtectionCard(onShowUninstallInfo)
        Spacer(Modifier.height(12.dp))
        DetailCard(ui, settings, expanded)
        Spacer(Modifier.height(12.dp))
        DeviceCard(ui)
        Spacer(Modifier.height(12.dp))
        HealthTip(ui, expanded)
        Spacer(Modifier.height(20.dp))
        ActionArea(
            ui = ui,
            settings = settings,
            expanded = expanded,
            planFill = planFill,
            etaMs = etaMs,
            onScan = onScan,
            onCancelExpand = onCancelExpand,
            onRelease = onRelease
        )
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun HomeHeader(ui: UiState, onRefresh: () -> Unit) {
    val c = MiTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("存储扩容", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = c.text)
            Spacer(Modifier.height(4.dp))
            Text("一键把手机内存占用扩大到 100%", fontSize = 13.sp, color = c.textSecondary)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(c.card)
                .clickable(onClick = onRefresh),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "刷新存储状态", tint = c.accent, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun HeroCard(ui: UiState, expanded: Boolean) {
    val c = MiTheme.colors
    val stats = ui.stats
    val expanding = ui.phase == Phase.EXPANDING

    val fraction: Float = when {
        expanding -> if (ui.progressTarget > 0L) (ui.progressWritten.toDouble() / ui.progressTarget.toDouble()).toFloat() else 0f
        else -> stats.usedFraction
    }
    val ringColors: List<Color> = when {
        expanding -> c.ringWarn
        expanded -> c.ringExpanded
        else -> c.ringIdle
    }
    val dotColor = if (expanded || expanding) c.orange else c.green

    MiCard {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            expanding -> "正在扩容"
                            expanded -> "已扩容 · 占用率 ${percentText(stats.usedFraction)}"
                            else -> "实时存储状态"
                        },
                        fontSize = 13.sp,
                        color = c.textSecondary
                    )
                }
                Text(
                    text = if (ui.lastRefreshMs > 0L) "更新于 ${formatClock(ui.lastRefreshMs)}" else "",
                    fontSize = 11.5.sp,
                    color = c.textTertiary
                )
            }
            Spacer(Modifier.height(10.dp))
            UsageRing(fraction = fraction, gradient = ringColors, size = 196.dp, strokeWidth = 16.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (expanding) {
                        Text(
                            text = "${(fraction.coerceIn(0f, 1f) * 100).toInt()}%",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        Spacer(Modifier.height(2.dp))
                        Text("扩容中", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.orange)
                    } else {
                        Text(
                            text = percentText(stats.usedFraction),
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.text
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (expanded) "目标已达成" else "已用空间",
                            fontSize = 13.sp,
                            color = c.textSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatCell(
                    modifier = Modifier.weight(1f),
                    label = if (expanding) "已写入" else "已用空间",
                    value = formatBytes(if (expanding) ui.progressWritten else stats.usedBytes),
                    valueColor = if (expanding) c.orange else c.text
                )
                StatDivider()
                StatCell(
                    modifier = Modifier.weight(1f),
                    label = if (expanding) "目标写入" else "可用空间",
                    value = formatBytes(if (expanding) ui.progressTarget else stats.freeBytes),
                    valueColor = if (expanding) c.text else if (expanded) c.orange else c.accent
                )
                StatDivider()
                StatCell(
                    modifier = Modifier.weight(1f),
                    label = "总容量",
                    value = formatBytes(stats.totalBytes),
                    valueColor = c.text
                )
            }
        }
    }
}

@Composable
private fun ProtectionCard(onShowUninstallInfo: () -> Unit) {
    val c = MiTheme.colors
    MiCard(horizontalPadding = 16.dp, verticalPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.VerifiedUser, c.green, c.greenSoft, size = 40.dp, iconSize = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("卸载保护已开启", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "已激活设备管理器，桌面与设置中均无法直接卸载本应用",
                    fontSize = 12.sp,
                    color = c.textSecondary,
                    lineHeight = 16.sp
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.accentSoft)
                    .clickable(onClick = onShowUninstallInfo)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("详情", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = c.accent)
            }
        }
    }
}

@Composable
private fun DetailCard(ui: UiState, settings: AppSettings, expanded: Boolean) {
    val c = MiTheme.colors
    val stats = ui.stats
    val expanding = ui.phase == Phase.EXPANDING
    val fillNow = if (expanding) ui.progressWritten else ui.fillBytes
    val planFill = StorageManager.computeFillTarget(stats, settings.targetPercent, settings.reserve.bytes)
    val projectedFraction = if (stats.totalBytes > 0L)
        ((stats.usedBytes + planFill).toDouble() / stats.totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
    else stats.usedFraction

    MiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("扩容详情", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.weight(1f))
            Text(
                text = "目标 ${settings.targetPercent}% · 余量 ${settings.reserve.label}",
                fontSize = 11.5.sp,
                color = c.textTertiary
            )
        }
        Spacer(Modifier.height(14.dp))
        DetailRow(
            icon = Icons.Rounded.Apps,
            tint = c.accent,
            bg = c.accentSoft,
            title = "本应用扩容占用",
            value = if (fillNow > 0L) formatBytes(fillNow) else "尚未扩容",
            highlight = fillNow > 0L
        )
        Spacer(Modifier.height(11.dp))
        DetailRow(
            icon = Icons.Rounded.PhoneAndroid,
            tint = c.green,
            bg = c.greenSoft,
            title = "应用本体占用",
            value = if (ui.apkBytes > 0L) formatBytes(ui.apkBytes) else "—",
            highlight = false
        )
        Spacer(Modifier.height(11.dp))
        DetailRow(
            icon = Icons.Rounded.Cached,
            tint = c.textSecondary,
            bg = c.cardAlt,
            title = "应用缓存",
            value = if (ui.cacheBytes > 0L) formatBytes(ui.cacheBytes) else "0 B",
            highlight = false
        )
        Spacer(Modifier.height(11.dp))
        DetailRow(
            icon = Icons.Rounded.DataUsage,
            tint = c.green,
            bg = c.greenSoft,
            title = "可扩容空间",
            value = formatBytes(stats.freeBytes),
            highlight = false
        )
        Spacer(Modifier.height(11.dp))
        DetailRow(
            icon = Icons.Rounded.Speed,
            tint = c.orange,
            bg = c.orangeSoft,
            title = if (expanded) "当前存储占用率" else "扩容后存储占用",
            value = percentText(if (expanded) stats.usedFraction else projectedFraction),
            highlight = true
        )
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    title: String,
    value: String,
    highlight: Boolean
) {
    val c = MiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon = icon, tint = tint, bg = bg, size = 32.dp, iconSize = 17.dp)
        Spacer(Modifier.width(12.dp))
        Text(text = title, fontSize = 14.sp, color = c.text, modifier = Modifier.weight(1f))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) tint else c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeviceCard(ui: UiState) {
    val c = MiTheme.colors
    val context = LocalContext.current
    val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()
    val deviceName = if (model.lowercase().startsWith(manufacturer.lowercase()) || manufacturer.isEmpty()) {
        model.ifEmpty { "未知设备" }
    } else {
        "$manufacturer $model".trim()
    }
    val os = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}"

    MiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("设备信息", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        val text = buildString {
                            appendLine("设备：$deviceName")
                            appendLine("系统：$os")
                            appendLine("存储总容量：${formatBytes(ui.stats.totalBytes)}")
                            appendLine("当前占用率：${percentText(ui.stats.usedFraction)}")
                            appendLine("可用空间：${formatBytes(ui.stats.freeBytes)}")
                            append("本应用扩容占用：${formatBytes(ui.fillBytes)}")
                        }
                        try {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("设备与存储信息", text))
                            Toast.makeText(context, "设备与存储信息已复制到剪贴板", Toast.LENGTH_SHORT).show()
                        } catch (_: Exception) {
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Info, null, tint = c.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("复制信息", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = c.accent)
            }
        }
        Spacer(Modifier.height(12.dp))
        InfoRow("设备型号", deviceName)
        Spacer(Modifier.height(8.dp))
        InfoRow("系统版本", os)
        Spacer(Modifier.height(8.dp))
        InfoRow("存储总容量", formatBytes(ui.stats.totalBytes))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val c = MiTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.5.sp, color = c.textSecondary)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = c.text,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HealthTip(ui: UiState, expanded: Boolean) {
    val c = MiTheme.colors
    val stats = ui.stats
    val frac = stats.usedFraction
    val warning = expanded || frac >= 0.85f || ui.fillBytes > 0L
    val bg = if (warning) c.orangeSoft else c.cardAlt
    val fg = if (warning) c.orangeText else c.textSecondary
    val iconTint = if (warning) c.orange else c.accent
    val text = when {
        expanded -> "空间已占满：如需恢复正常使用，请点击下方「释放空间，恢复原状」。"
        frac >= 0.95f -> "空间几乎占满：仅剩 ${formatBytes(stats.freeBytes)}，可扩容的空间已经很小。"
        ui.fillBytes > 0L -> "检测到本应用仍占用 ${formatBytes(ui.fillBytes)}，可点击下方「释放已占用空间」恢复。"
        frac >= 0.85f -> "空间较紧张：扩容后将占用剩余空间，请确保已备份重要数据。"
        else -> "空间充足：扩容会占满剩余空间，可能导致其他应用无法保存文件、拍照或更新，请提前备份重要数据。"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (warning) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, fontSize = 12.sp, color = fg, lineHeight = 17.sp)
    }
}

@Composable
private fun ActionArea(
    ui: UiState,
    settings: AppSettings,
    expanded: Boolean,
    planFill: Long,
    etaMs: Long,
    onScan: () -> Unit,
    onCancelExpand: () -> Unit,
    onRelease: () -> Unit
) {
    val c = MiTheme.colors
    val scanning = ui.phase == Phase.SCANNING
    val expanding = ui.phase == Phase.EXPANDING

    // Cycling scan stage captions.
    var scanStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(scanning) {
        if (scanning) {
            var i = 0
            while (true) {
                scanStep = i % SCAN_STEPS.size
                i++
                delay(500)
            }
        }
    }

    when {
        expanding -> {
            val frac = if (ui.progressTarget > 0L)
                (ui.progressWritten.toDouble() / ui.progressTarget.toDouble()).toFloat().coerceIn(0f, 1f)
            else 0f
            val remainMs = if (ui.speedBytesPerSec > 0L && ui.progressTarget > ui.progressWritten)
                (ui.progressTarget - ui.progressWritten) * 1000L / ui.speedBytesPerSec else 0L
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("正在扩容… ${(frac * 100).toInt()}%", fontSize = 13.sp, color = c.textSecondary)
                    Text(
                        text = buildString {
                            val sp = formatSpeed(ui.speedBytesPerSec)
                            if (sp.isNotEmpty()) append(sp)
                            if (remainMs > 0L) {
                                if (isNotEmpty()) append(" · ")
                                append("约剩 ${formatDuration(remainMs)}")
                            }
                        },
                        fontSize = 13.sp,
                        color = c.textSecondary
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = c.orange,
                    trackColor = c.orange.copy(alpha = 0.18f)
                )
                Spacer(Modifier.height(18.dp))
                MiGhostButton(
                    text = "停止扩容并释放空间",
                    onClick = onCancelExpand,
                    contentColor = c.red,
                    container = c.card,
                    borderColor = c.red.copy(alpha = 0.3f)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (settings.keepScreenOn) "扩容过程中请保持应用在前台，屏幕已保持常亮" else "扩容过程中请保持应用在前台，不要锁屏或清理后台",
                    fontSize = 12.sp,
                    color = c.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        expanded -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFFA53D), c.orange))),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "已扩容至 ${percentText(ui.stats.usedFraction)}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                MiGhostButton(
                    text = if (ui.releasing) "正在释放空间…" else "释放空间，恢复原状",
                    onClick = onRelease,
                    enabled = !ui.releasing,
                    contentColor = c.accent,
                    container = c.card,
                    borderColor = c.accent.copy(alpha = 0.18f)
                )
            }
        }

        else -> {
            val hasLeftoverFill = ui.fillBytes > 0L
            Column(modifier = Modifier.fillMaxWidth()) {
                MiPrimaryButton(
                    text = if (scanning) "正在扫描剩余内存…" else "把手机内存扩大到100%",
                    onClick = onScan,
                    loading = scanning,
                    leadingIcon = if (!scanning) {
                        { Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                    } else null
                )
                if (hasLeftoverFill && !scanning) {
                    Spacer(Modifier.height(12.dp))
                    MiGhostButton(
                        text = if (ui.releasing) "正在释放空间…" else "释放已占用空间",
                        onClick = onRelease,
                        enabled = !ui.releasing,
                        contentColor = c.accent,
                        container = c.card,
                        borderColor = c.accent.copy(alpha = 0.18f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (scanning) {
                        CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(SCAN_STEPS[scanStep % SCAN_STEPS.size], fontSize = 12.sp, color = c.textTertiary)
                    } else {
                        Text(
                            text = if (planFill > 0L)
                                "扫描 → 确认风险 → 一键扩容 · 预计耗时 ${formatDuration(etaMs)}"
                            else
                                "当前占用率已达目标 ${settings.targetPercent}%，无需再次扩容",
                            fontSize = 12.sp,
                            color = c.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private fun formatClock(millis: Long): String {
    return try {
        java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(millis))
    } catch (e: Exception) {
        ""
    }
}