package com.memexpand.full.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memexpand.full.AppSettings
import com.memexpand.full.HistoryEntry
import com.memexpand.full.MainViewModel
import com.memexpand.full.Notifier
import com.memexpand.full.Phase
import com.memexpand.full.StorageManager
import com.memexpand.full.UiState
import kotlinx.coroutines.delay

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("扩容", Icons.Rounded.Bolt),
    HISTORY("记录", Icons.Rounded.History),
    SETTINGS("设置", Icons.Rounded.Settings)
}

fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun MainScaffold(
    ui: UiState,
    settings: AppSettings,
    history: List<HistoryEntry>,
    versionName: String,
    viewModel: MainViewModel,
    onUninstallNow: () -> Unit
) {
    val c = MiTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var tabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
    val currentTab = MainTab.entries.firstOrNull { it.name == tabName } ?: MainTab.HOME
    var showUninstallInfo by rememberSaveable { mutableStateOf(false) }
    var showUninstallConfirm by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showExitConfirm by rememberSaveable { mutableStateOf(false) }

    val expanding = ui.phase == Phase.EXPANDING

    val tick: () -> Unit = {
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // Periodic auto refresh while the home page is visible.
    LaunchedEffect(settings.autoRefresh, currentTab) {
        if (settings.autoRefresh && currentTab == MainTab.HOME) {
            while (true) {
                delay(3000)
                viewModel.refresh()
            }
        }
    }

    // Bring the user back to the home tab whenever a flow needs attention there.
    LaunchedEffect(ui.scanResult) {
        if (ui.scanResult != null) tabName = MainTab.HOME.name
    }
    LaunchedEffect(expanding) {
        if (expanding) tabName = MainTab.HOME.name
    }

    // Keep the screen awake during expansion (optional).
    DisposableEffect(expanding, settings.keepScreenOn) {
        val window = context.findActivity()?.window
        if (expanding && settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Result feedback: haptics, sound, notification.
    val result = ui.result
    LaunchedEffect(result) {
        val r = result ?: return@LaunchedEffect
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (settings.sound) Notifier.playResultSound(context)
        if (settings.notifications) Notifier.notifyResult(context, r)
    }

    // Back handling: confirm before leaving during expansion, otherwise return to home tab.
    BackHandler(enabled = expanding) { showExitConfirm = true }
    BackHandler(enabled = !expanding && currentTab != MainTab.HOME) { tabName = MainTab.HOME.name }

    Box(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                when (currentTab) {
                    MainTab.HOME -> HomeScreen(
                        ui = ui,
                        settings = settings,
                        onScan = { tick(); viewModel.startScan() },
                        onCancelExpand = { tick(); viewModel.cancelExpand() },
                        onRelease = { tick(); viewModel.releaseSpace() },
                        onRefresh = { tick(); viewModel.refresh() },
                        onShowUninstallInfo = { showUninstallInfo = true }
                    )
                    MainTab.HISTORY -> HistoryScreen(
                        history = history,
                        onClear = { showClearConfirm = true }
                    )
                    MainTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        versionName = versionName,
                        onUpdate = { transform -> viewModel.updateSettings(transform) },
                        onUninstall = { showUninstallConfirm = true },
                        onShowUninstallInfo = { showUninstallInfo = true }
                    )
                }
            }
            BottomBar(currentTab) { tab ->
                tick()
                tabName = tab.name
            }
        }

        // ---------------------------------------------------------- dialogs

        val scan = ui.scanResult
        if (scan != null && ui.phase == Phase.IDLE && !expanding) {
            val plan = StorageManager.computeFillTarget(scan, settings.targetPercent, settings.reserve.bytes)
            val estSpeed = if (settings.lastSpeedBps > 0L) settings.lastSpeedBps else 300L * 1024 * 1024
            val estMs = if (estSpeed > 0L) plan * 1000L / estSpeed else 0L
            ScanResultDialog(
                stats = scan,
                planFillBytes = plan,
                targetPercent = settings.targetPercent,
                estimatedMs = estMs,
                onRescan = { tick(); viewModel.startScan() },
                onContinue = { tick(); viewModel.continueToRisk() },
                onDismiss = { viewModel.dismissScan() }
            )
        }
        if (ui.showRiskDialog) {
            val plan = StorageManager.computeFillTarget(ui.stats, settings.targetPercent, settings.reserve.bytes)
            RiskDialog(
                stats = ui.stats,
                planFillBytes = plan,
                targetPercent = settings.targetPercent,
                longPressConfirm = settings.longPressConfirm,
                onCancel = { viewModel.dismissRisk() },
                onAgree = { tick(); viewModel.confirmRisk() }
            )
        }
        ui.preflight?.let { info ->
            PreflightDialog(
                info = info,
                onDismiss = { viewModel.dismissPreflight() },
                onProceed = { tick(); viewModel.proceedAfterPreflight() }
            )
        }
        ui.result?.let { r ->
            ResultDialog(info = r, onDismiss = { viewModel.dismissResult() })
        }
        if (showExitConfirm) {
            ConfirmDialog(
                title = "正在扩容",
                message = "退出应用将停止本次扩容，并自动释放已写入的空间。确定要停止扩容吗？",
                confirmText = "停止扩容",
                cancelText = "继续扩容",
                danger = true,
                onDismiss = { showExitConfirm = false },
                onConfirm = {
                    showExitConfirm = false
                    viewModel.cancelExpand()
                }
            )
        }
        if (showUninstallInfo) {
            UninstallProtectionDialog(
                onDismiss = { showUninstallInfo = false },
                onUninstall = {
                    showUninstallInfo = false
                    showUninstallConfirm = true
                }
            )
        }
        if (showUninstallConfirm) {
            ConfirmDialog(
                title = "解除保护并卸载？",
                message = "解除后将关闭卸载保护，桌面即可卸载本应用；本应用占用的扩容空间会被一并清除，存储恢复原状。",
                confirmText = "确认卸载",
                danger = true,
                onDismiss = { showUninstallConfirm = false },
                onConfirm = {
                    showUninstallConfirm = false
                    onUninstallNow()
                }
            )
        }
        if (showClearConfirm) {
            ConfirmDialog(
                title = "清空操作记录？",
                message = "将删除全部历史记录，且无法恢复。",
                confirmText = "清空",
                danger = true,
                onDismiss = { showClearConfirm = false },
                onConfirm = {
                    showClearConfirm = false
                    viewModel.clearHistory()
                }
            )
        }
    }
}

@Composable
private fun BottomBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    val c = MiTheme.colors
    Box(modifier = Modifier.fillMaxWidth().background(c.card)) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            ThinDivider()
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == current
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) c.accent else c.textTertiary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            color = if (selected) c.accent else c.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}