package com.memexpand.full.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.memexpand.full.Accent
import com.memexpand.full.AppSettings
import com.memexpand.full.FontSizeOpt
import com.memexpand.full.ReserveOpt
import com.memexpand.full.TargetOpt
import com.memexpand.full.ThemeMode

@Composable
fun SettingsScreen(
    settings: AppSettings,
    versionName: String,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onUninstall: () -> Unit,
    onShowUninstallInfo: () -> Unit
) {
    val c = MiTheme.colors
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdate { it.copy(notifications = true) }
        } else {
            Toast.makeText(context, "未授予通知权限，无法开启完成提醒", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text("设置", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(4.dp))
        Text("个性化你的扩容体验", fontSize = 13.sp, color = c.textSecondary)

        SectionTitle("外观")
        MiCard(horizontalPadding = 16.dp, verticalPadding = 4.dp) {
            ClickRow(
                title = "深色模式",
                subtitle = "当前：${settings.themeMode.label}",
                onClick = { dialog = "theme" }
            )
            ThinDivider()
            AccentPicker(settings.accent) { accent ->
                onUpdate { it.copy(accent = accent) }
            }
            ThinDivider()
            ClickRow(
                title = "界面字号",
                subtitle = "当前：${settings.fontSize.label}",
                onClick = { dialog = "font" }
            )
        }

        SectionTitle("交互与提醒")
        MiCard(horizontalPadding = 16.dp, verticalPadding = 4.dp) {
            SwitchRow(
                title = "震动反馈",
                subtitle = "按钮点击与扩容完成时轻微震动",
                checked = settings.haptics,
                onCheckedChange = { v -> onUpdate { it.copy(haptics = v) } }
            )
            ThinDivider()
            SwitchRow(
                title = "完成提示音",
                subtitle = "扩容结束、停止或失败时播放提示音",
                checked = settings.sound,
                onCheckedChange = { v -> onUpdate { it.copy(sound = v) } }
            )
            ThinDivider()
            SwitchRow(
                title = "系统通知提醒",
                subtitle = "扩容结束时发送通知（需要通知权限）",
                checked = settings.notifications,
                onCheckedChange = { v ->
                    if (!v) {
                        onUpdate { it.copy(notifications = false) }
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onUpdate { it.copy(notifications = true) }
                    }
                }
            )
            ThinDivider()
            SwitchRow(
                title = "扩容时屏幕常亮",
                subtitle = "防止扩容中途锁屏中断",
                checked = settings.keepScreenOn,
                onCheckedChange = { v -> onUpdate { it.copy(keepScreenOn = v) } }
            )
            ThinDivider()
            SwitchRow(
                title = "防误触长按确认",
                subtitle = "风险确认时需长按 1.5 秒才会开始扩容",
                checked = settings.longPressConfirm,
                onCheckedChange = { v -> onUpdate { it.copy(longPressConfirm = v) } }
            )
            ThinDivider()
            SwitchRow(
                title = "扩容前环境检查",
                subtitle = "自动检查电量、电池温度与省电模式",
                checked = settings.preflightCheck,
                onCheckedChange = { v -> onUpdate { it.copy(preflightCheck = v) } }
            )
            ThinDivider()
            SwitchRow(
                title = "实时刷新存储状态",
                subtitle = "首页每 3 秒自动刷新占用率",
                checked = settings.autoRefresh,
                onCheckedChange = { v -> onUpdate { it.copy(autoRefresh = v) } }
            )
        }

        SectionTitle("扩容")
        MiCard(horizontalPadding = 16.dp, verticalPadding = 4.dp) {
            ClickRow(
                title = "目标占用率",
                subtitle = "当前：${settings.targetPercent}%",
                onClick = { dialog = "target" }
            )
            ThinDivider()
            ClickRow(
                title = "安全余量",
                subtitle = "当前：${settings.reserve.label} · ${settings.reserve.desc}",
                onClick = { dialog = "reserve" }
            )
            ThinDivider()
            ClickRow(
                title = "卸载保护",
                subtitle = "已开启 · 桌面与设置中无法直接卸载本应用",
                value = "详情",
                titleColor = c.green,
                onClick = onShowUninstallInfo
            )
        }

        SectionTitle("帮助与关于")
        MiCard(horizontalPadding = 16.dp, verticalPadding = 4.dp) {
            ClickRow(title = "使用教程", subtitle = "四步快速上手", onClick = { dialog = "help" })
            ThinDivider()
            ClickRow(title = "常见问题", subtitle = "关于扩容与卸载保护的解答", onClick = { dialog = "faq" })
            ThinDivider()
            ClickRow(
                title = "分享应用",
                subtitle = "把「内存扩容」推荐给朋友",
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "推荐一个有趣的存储工具「内存扩容」：一键把手机存储占用扩大到 100%，还能开启卸载保护防止误删！"
                            )
                        }
                        context.startActivity(Intent.createChooser(intent, "分享应用"))
                    } catch (e: Exception) {
                        Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            ThinDivider()
            ClickRow(title = "关于与免责声明", subtitle = "版本 $versionName", onClick = { dialog = "about" })
        }

        Spacer(Modifier.height(20.dp))
        MiGhostButton(
            text = "解除保护并卸载",
            onClick = onUninstall,
            contentColor = c.red,
            container = c.card,
            borderColor = c.red.copy(alpha = 0.3f)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "内存扩容 v$versionName · 本地运行，不联网、不收集任何数据",
            fontSize = 11.5.sp,
            color = c.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
    }

    when (dialog) {
        "theme" -> {
            val options = ThemeMode.entries
            ChoiceDialog(
                title = "深色模式",
                options = options.map { ChoiceItem(it.label) },
                selectedIndex = options.indexOf(settings.themeMode),
                onSelect = { index ->
                    onUpdate { it.copy(themeMode = options[index]) }
                    dialog = null
                },
                onDismiss = { dialog = null }
            )
        }
        "font" -> {
            val options = FontSizeOpt.entries
            ChoiceDialog(
                title = "界面字号",
                options = options.map { ChoiceItem(it.label, if (it == FontSizeOpt.NORMAL) "默认大小" else "字号 x${it.scale}") },
                selectedIndex = options.indexOf(settings.fontSize),
                onSelect = { index ->
                    onUpdate { it.copy(fontSize = options[index]) }
                    dialog = null
                },
                onDismiss = { dialog = null }
            )
        }
        "target" -> {
            val options = TargetOpt.entries
            val selected = options.indexOfFirst { it.percent == settings.targetPercent }.coerceAtLeast(0)
            ChoiceDialog(
                title = "目标占用率",
                options = options.map { ChoiceItem(it.label, it.desc) },
                selectedIndex = selected,
                onSelect = { index ->
                    onUpdate { it.copy(targetPercent = options[index].percent) }
                    dialog = null
                },
                onDismiss = { dialog = null }
            )
        }
        "reserve" -> {
            val options = ReserveOpt.entries
            ChoiceDialog(
                title = "安全余量",
                options = options.map { ChoiceItem(it.label, it.desc) },
                selectedIndex = options.indexOf(settings.reserve),
                onSelect = { index ->
                    onUpdate { it.copy(reserve = options[index]) }
                    dialog = null
                },
                onDismiss = { dialog = null }
            )
        }
        "help" -> HelpDialog(onDismiss = { dialog = null })
        "faq" -> FaqDialog(onDismiss = { dialog = null })
        "about" -> AboutDialog(versionName = versionName, onDismiss = { dialog = null })
    }
}

@Composable
private fun SectionTitle(text: String) {
    val c = MiTheme.colors
    Text(
        text = text,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        color = c.textSecondary,
        modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun ClickRow(
    title: String,
    subtitle: String = "",
    value: String = "",
    titleColor: Color? = null,
    onClick: () -> Unit
) {
    val c = MiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor ?: c.text)
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.sp, color = c.textSecondary, lineHeight = 16.sp)
            }
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(value, fontSize = 13.sp, color = c.accent, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(2.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textTertiary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = MiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.text)
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.sp, color = c.textSecondary, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = c.accent,
                checkedBorderColor = c.accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = c.textTertiary.copy(alpha = 0.35f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun AccentPicker(selected: Accent, onSelect: (Accent) -> Unit) {
    val c = MiTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("主题色", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.text, modifier = Modifier.weight(1f))
            Text(selected.label, fontSize = 12.5.sp, color = c.textSecondary)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Accent.entries.forEach { accent ->
                val color = Color(accent.primary)
                val isSelected = accent == selected
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (isSelected) Modifier.border(2.5.dp, c.card, CircleShape) else Modifier
                            )
                            .then(
                                if (isSelected) Modifier.border(0.8.dp, color, CircleShape) else Modifier
                            )
                            .clickable { onSelect(accent) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = accent.label,
                        fontSize = 10.5.sp,
                        color = if (isSelected) c.accent else c.textSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}