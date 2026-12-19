package com.memexpand.full.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.memexpand.full.ExpandResult
import com.memexpand.full.PreflightInfo
import com.memexpand.full.ResultInfo
import com.memexpand.full.StorageStats
import com.memexpand.full.formatBytes
import com.memexpand.full.formatDuration
import com.memexpand.full.percentText
import kotlinx.coroutines.launch

@Composable
fun MiDialog(
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MiTheme.colors
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissible,
            dismissOnBackPress = dismissible
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(c.card)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

// ---------------------------------------------------------------- scan result

@Composable
fun ScanResultDialog(
    stats: StorageStats,
    planFillBytes: Long,
    targetPercent: Int,
    estimatedMs: Long,
    onRescan: () -> Unit,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MiTheme.colors
    val projected = if (stats.totalBytes > 0L)
        ((stats.usedBytes + planFillBytes).toDouble() / stats.totalBytes.toDouble()).toFloat()
    else 0f
    MiDialog(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(c.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Radar, null, tint = c.accent, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("扫描完成", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text("已扫描手机剩余可用内存", fontSize = 13.sp, color = c.textSecondary)
        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.cardAlt)
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("剩余可用空间", fontSize = 12.5.sp, color = c.textSecondary)
            Spacer(Modifier.height(6.dp))
            Text(formatBytes(stats.freeBytes), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = c.accent)
            Spacer(Modifier.height(8.dp))
            if (planFillBytes > 0L) {
                Text(
                    text = "将占用 ${formatBytes(planFillBytes)}，扩容后占用率约 ${percentText(projected)}（目标 $targetPercent%）",
                    fontSize = 12.5.sp,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "预计耗时约 ${formatDuration(estimatedMs)}",
                    fontSize = 12.5.sp,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "当前占用率 ${percentText(stats.usedFraction)}，已达到目标 $targetPercent% 或剩余空间已在安全余量内，无需再次扩容。",
                    fontSize = 12.5.sp,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            MiSmallGhostButton(text = "重新扫描", onClick = onRescan, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            MiSmallPrimaryButton(
                text = "继续扩容",
                onClick = onContinue,
                enabled = planFillBytes > 0L,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// ---------------------------------------------------------------- risk consent

@Composable
private fun RiskItem(text: String) {
    val c = MiTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(c.orange)
        )
        Spacer(Modifier.width(9.dp))
        Text(text = text, fontSize = 13.sp, color = c.orangeText, lineHeight = 18.sp)
    }
}

@Composable
private fun HoldToConfirmButton(
    text: String,
    enabled: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MiTheme.colors
    val scope = rememberCoroutineScope()
    var progress by remember { mutableFloatStateOf(0f) }
    var pressing by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFFFF9A3D), c.orange)))
            .alpha(if (enabled) 1f else 0.35f)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressing = true
                        val job = scope.launch {
                            animate(0f, 1f, animationSpec = tween(1500, easing = LinearEasing)) { v, _ ->
                                progress = v
                            }
                            if (pressing) {
                                pressing = false
                                progress = 0f
                                onConfirm()
                            }
                        }
                        tryAwaitRelease()
                        pressing = false
                        job.cancel()
                        progress = 0f
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(Color.White.copy(alpha = 0.28f))
        )
        Text(
            text = if (pressing) "继续按住…" else text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
fun RiskDialog(
    stats: StorageStats,
    planFillBytes: Long,
    targetPercent: Int,
    longPressConfirm: Boolean,
    onCancel: () -> Unit,
    onAgree: () -> Unit
) {
    val c = MiTheme.colors
    var accepted by remember { mutableStateOf(false) }
    val projected = if (stats.totalBytes > 0L)
        ((stats.usedBytes + planFillBytes).toDouble() / stats.totalBytes.toDouble()).toFloat()
    else 0f
    MiDialog(onDismiss = onCancel) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(c.orangeSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.WarningAmber, null, tint = c.orange, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("风险提示", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "将占用 ${formatBytes(planFillBytes)} 空间，使存储占用率达到约 ${percentText(projected)}（目标 $targetPercent%），可能带来以下风险：",
            fontSize = 13.sp,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.orangeSoft)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            RiskItem("应用可能无法打开、闪退或功能异常")
            Spacer(Modifier.height(9.dp))
            RiskItem("无法保存文件、拍照、下载或安装应用")
            Spacer(Modifier.height(9.dp))
            RiskItem("系统可能卡顿、发热或自动重启")
            Spacer(Modifier.height(9.dp))
            RiskItem("严重时部分系统服务异常，需恢复出厂设置")
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { accepted = !accepted }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (accepted) c.accent else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (accepted) c.accent else c.textTertiary,
                        shape = RoundedCornerShape(7.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (accepted) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "我已知晓并接受以上全部风险",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = c.text
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            MiSmallGhostButton(text = "取消", onClick = onCancel, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            if (longPressConfirm) {
                HoldToConfirmButton(
                    text = "长按 1.5 秒确认扩容",
                    enabled = accepted,
                    onConfirm = onAgree,
                    modifier = Modifier.weight(1f)
                )
            } else {
                MiSmallPrimaryButton(
                    text = "同意并扩容",
                    onClick = onAgree,
                    enabled = accepted,
                    modifier = Modifier.weight(1f),
                    colors = listOf(Color(0xFFFF9A3D), c.orange)
                )
            }
        }
        if (longPressConfirm) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "防误触已开启：长按按钮 1.5 秒才会开始扩容",
                fontSize = 11.5.sp,
                color = c.textTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------- pre-flight

@Composable
fun PreflightDialog(info: PreflightInfo, onDismiss: () -> Unit, onProceed: () -> Unit) {
    val c = MiTheme.colors
    MiDialog(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (info.blocking) c.accentSoft else c.orangeSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (info.blocking) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (info.blocking) c.accent else c.orange,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(info.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.cardAlt)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            info.messages.forEachIndexed { index, msg ->
                if (index > 0) Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (info.blocking) c.accent else c.orange)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(msg, fontSize = 13.sp, color = c.text, lineHeight = 19.sp)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (info.blocking) {
            MiPrimaryButton(text = "知道了", onClick = onDismiss)
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                MiSmallGhostButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                MiSmallPrimaryButton(
                    text = "仍要扩容",
                    onClick = onProceed,
                    modifier = Modifier.weight(1f),
                    colors = listOf(Color(0xFFFF9A3D), c.orange)
                )
            }
        }
    }
}

// ---------------------------------------------------------------- result

@Composable
fun ResultDialog(info: ResultInfo, onDismiss: () -> Unit) {
    val c = MiTheme.colors
    val bg: Color
    val tint: Color
    val icon = when (info.kind) {
        ExpandResult.Kind.SUCCESS -> {
            bg = c.greenSoft
            tint = c.green
            Icons.Rounded.CheckCircle
        }
        ExpandResult.Kind.STOPPED -> {
            bg = c.accentSoft
            tint = c.accent
            Icons.Rounded.Restore
        }
        else -> {
            bg = c.orangeSoft
            tint = c.orange
            Icons.Rounded.ErrorOutline
        }
    }
    MiDialog(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(info.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(8.dp))
        Text(
            text = info.message,
            fontSize = 14.sp,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(22.dp))
        MiPrimaryButton(text = "完成", onClick = onDismiss)
    }
}

// ---------------------------------------------------------------- generic confirm / choice

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String = "取消",
    danger: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val c = MiTheme.colors
    MiDialog(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(if (danger) c.redSoft else c.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (danger) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (danger) c.red else c.accent,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            fontSize = 14.sp,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(22.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            MiSmallGhostButton(text = cancelText, onClick = onDismiss, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            if (danger) {
                MiSmallPrimaryButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    colors = listOf(Color(0xFFFF7A70), c.red)
                )
            } else {
                MiSmallPrimaryButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

data class ChoiceItem(val title: String, val desc: String = "")

@Composable
fun ChoiceDialog(
    title: String,
    options: List<ChoiceItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MiTheme.colors
    MiDialog(onDismiss = onDismiss) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.cardAlt)
        ) {
            options.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(index) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                        if (item.desc.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(item.desc, fontSize = 12.sp, color = c.textSecondary, lineHeight = 16.sp)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    if (index == selectedIndex) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = c.accent, modifier = Modifier.size(21.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, c.textTertiary, CircleShape)
                        )
                    }
                }
                if (index < options.lastIndex) ThinDivider()
            }
        }
        Spacer(Modifier.height(14.dp))
        MiSmallGhostButton(
            text = "取消",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------------- uninstall protection

@Composable
fun UninstallProtectionDialog(onDismiss: () -> Unit, onUninstall: () -> Unit) {
    val c = MiTheme.colors
    MiDialog(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(c.greenSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = c.green, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("卸载保护已开启", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.cardAlt)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            InfoLine("已激活系统设备管理器，系统会保护本应用：在桌面或系统设置中点击卸载都会被拦截，防止被误删。", c)
            Spacer(Modifier.height(9.dp))
            InfoLine("扩容占用的空间保存在本应用数据中，卸载本应用会一并清除，存储立即恢复原状。", c)
            Spacer(Modifier.height(9.dp))
            InfoLine("如需卸载：点击下方「解除保护并卸载」，系统会先关闭卸载保护，再弹出卸载确认框。", c)
        }
        Spacer(Modifier.height(18.dp))
        MiPrimaryButton(text = "知道了", onClick = onDismiss)
        Spacer(Modifier.height(10.dp))
        MiGhostButton(
            text = "解除保护并卸载",
            onClick = onUninstall,
            contentColor = c.red,
            container = c.card,
            borderColor = c.red.copy(alpha = 0.35f)
        )
    }
}

@Composable
private fun InfoLine(text: String, c: MiPalette) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(c.accent)
        )
        Spacer(Modifier.width(9.dp))
        Text(text, fontSize = 13.sp, color = c.text, lineHeight = 19.sp)
    }
}

// ---------------------------------------------------------------- help / FAQ / about

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    val c = MiTheme.colors
    val steps = listOf(
        "激活设备管理员" to "首次打开会自动弹出系统授权框，点击「激活」后即进入主界面，同时开启卸载保护（桌面无法直接卸载本应用）。",
        "扫描剩余内存" to "在首页点击「把手机内存扩大到100%」，等待扫描完成，查看剩余可用空间与预计耗时。",
        "确认风险" to "勾选「我已知晓并接受以上全部风险」后点击「同意并扩容」。若开启防误触，需要长按 1.5 秒确认。",
        "扩容与恢复" to "等待进度到 100% 即完成；想恢复原状时，点击首页的「释放空间，恢复原状」。"
    )
    MiDialog(onDismiss = onDismiss) {
        Text("使用教程", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(16.dp))
        steps.forEachIndexed { i, (title, desc) ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(c.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                    Spacer(Modifier.height(2.dp))
                    Text(desc, fontSize = 12.5.sp, color = c.textSecondary, lineHeight = 18.sp)
                }
            }
            if (i < steps.lastIndex) Spacer(Modifier.height(14.dp))
        }
        Spacer(Modifier.height(20.dp))
        MiPrimaryButton(text = "我知道了", onClick = onDismiss)
    }
}

@Composable
fun FaqDialog(onDismiss: () -> Unit) {
    val c = MiTheme.colors
    val faqs = listOf(
        "扩容后显示 100% 是真的吗？" to "是真的。本应用会在自己的数据目录写入一个与目标等大的文件，系统统计的占用率随之升高，可在系统设置的存储空间页面核对。",
        "为什么桌面无法卸载这个应用？" to "激活设备管理器后，系统会保护该应用不被直接卸载，防止误删。需要卸载时，请在「设置」或首页的卸载保护详情中点击「解除保护并卸载」。",
        "扩容会损坏手机吗？" to "不会损坏硬件。扩容只是占满剩余存储空间，删除扩容文件即可完全恢复；但占满期间其他应用可能无法保存数据。",
        "如何恢复原来的空间？" to "在首页点击「释放空间，恢复原状」；或者解除保护并卸载应用，占用的空间会全部释放。",
        "重启手机后扩容还在吗？" to "在的。扩容文件保存在应用数据中，重启后依然占用空间；再次打开应用会自动识别已扩容状态。",
        "扩容时退出应用会怎样？" to "扩容过程中退出应用会自动停止扩容并释放本次已写入的空间，不会留下残留文件。",
        "为什么可以选择 98% / 95% / 90%？" to "目标占用率越低，给系统和自己的余量越多。选择「100%」时会用满全部可用空间（仅保留安全余量）。",
        "安全余量是什么意思？" to "扩容时保留的一小块不占用空间，避免文件系统真正写满导致系统异常。选 1MB 即可达到 100%。"
    )
    var expanded by remember { mutableIntStateOf(-1) }
    MiDialog(onDismiss = onDismiss) {
        Text("常见问题", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.cardAlt)
        ) {
            faqs.forEachIndexed { index, (q, a) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = if (expanded == index) -1 else index }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = q,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.text,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (expanded == index) "收起" else "展开",
                            fontSize = 12.sp,
                            color = c.accent
                        )
                    }
                    if (expanded == index) {
                        Spacer(Modifier.height(6.dp))
                        Text(text = a, fontSize = 13.sp, color = c.textSecondary, lineHeight = 19.sp)
                    }
                }
                if (index < faqs.lastIndex) ThinDivider()
            }
        }
        Spacer(Modifier.height(16.dp))
        MiPrimaryButton(text = "关闭", onClick = onDismiss)
    }
}

@Composable
fun AboutDialog(versionName: String, onDismiss: () -> Unit) {
    val c = MiTheme.colors
    MiDialog(onDismiss = onDismiss) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(c.accentBright, c.accent))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("内存扩容", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text)
        Spacer(Modifier.height(4.dp))
        Text("版本 $versionName", fontSize = 13.sp, color = c.textSecondary)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "一键扫描剩余内存，把本应用的占用扩大到目标值，将手机存储占用率提升到 100%；激活设备管理器后还可在桌面上防止误卸载。",
            fontSize = 13.5.sp,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.orangeSoft)
                .padding(14.dp)
        ) {
            Text("免责声明", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.orangeText)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "本应用仅用于存储占满演示与技术体验。扩容期间请勿存放重要数据；因占满空间造成的应用异常、数据丢失或不便，需由使用者自行承担。",
                fontSize = 12.sp,
                color = c.orangeText,
                lineHeight = 18.sp
            )
        }
        Spacer(Modifier.height(20.dp))
        MiPrimaryButton(text = "关闭", onClick = onDismiss)
    }
}