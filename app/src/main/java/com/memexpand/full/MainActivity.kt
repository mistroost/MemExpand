package com.memexpand.full

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.memexpand.full.ui.AdminScreen
import com.memexpand.full.ui.LocalMiPalette
import com.memexpand.full.ui.MainScaffold
import com.memexpand.full.ui.paletteFor
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var adminActive by mutableStateOf(false)
    private var activating by mutableStateOf(false)
    private var adminError by mutableStateOf<String?>(null)
    private var pendingAction by mutableStateOf<String?>(null)
    private var autoRequested = false
    private val versionName: String by lazy {
        try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "2.1.0"
        } catch (e: Exception) {
            "2.1.0"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightScrim = 0xFFF4F5F7.toInt()
        val darkScrim = 0xFF0F1115.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(lightScrim, darkScrim)
        )
        adminActive = AdminReceiver.isActive(this)
        handleIntent(intent)

        setContent {
            val ui by viewModel.ui.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val history by viewModel.history.collectAsStateWithLifecycle()

            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val palette = remember(dark, settings.accent) { paletteFor(dark, settings.accent) }

            val view = LocalView.current
            SideEffect {
                val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }

            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, settings.fontSize) {
                Density(baseDensity.density, baseDensity.fontScale * settings.fontSize.scale)
            }

            CompositionLocalProvider(
                LocalMiPalette provides palette,
                LocalDensity provides scaledDensity
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = palette.bg) {
                    if (adminActive) {
                        MainScaffold(
                            ui = ui,
                            settings = settings,
                            history = history,
                            versionName = versionName,
                            viewModel = viewModel,
                            onUninstallNow = { deactivateAndUninstall() }
                        )
                    } else {
                        AdminScreen(
                            activating = activating,
                            errorMessage = adminError,
                            onActivate = { requestAdmin() }
                        )
                    }
                }
            }

            // First launch: automatically ask for Device Admin (also enables uninstall protection).
            LaunchedEffect(adminActive) {
                if (!adminActive && !autoRequested) {
                    autoRequested = true
                    kotlinx.coroutines.delay(500)
                    if (!adminActive) requestAdmin()
                }
            }

            // Launcher shortcut actions (long-press the app icon).
            LaunchedEffect(adminActive, pendingAction) {
                val action = pendingAction
                if (adminActive && action != null) {
                    pendingAction = null
                    when (action) {
                        ACTION_QUICK_EXPAND -> viewModel.startScan()
                        ACTION_QUICK_RELEASE -> viewModel.releaseSpace()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_QUICK_EXPAND -> {
                pendingAction = "expand"
                intent.action = Intent.ACTION_MAIN
            }
            ACTION_QUICK_RELEASE -> {
                pendingAction = "release"
                intent.action = Intent.ACTION_MAIN
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val active = AdminReceiver.isActive(this)
        adminActive = active
        activating = false
        if (active) {
            adminError = null
            viewModel.refresh()
        }
    }

    private fun requestAdmin() {
        try {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, AdminReceiver.componentName(this@MainActivity))
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "激活后将开启卸载保护（桌面无法直接卸载本应用），并用于扫描剩余内存、把存储占用扩大到 100%。"
                )
            }
            activating = true
            adminError = null
            startActivity(intent)
            // The system dialog may not pause us immediately; reset shortly so the button is usable again.
            window.decorView.postDelayed({
                if (!AdminReceiver.isActive(this)) activating = false
            }, 2000)
        } catch (e: Exception) {
            activating = false
            adminError = "无法调起设备管理器：${e.message ?: "未知错误"}"
            Toast.makeText(this, adminError, Toast.LENGTH_LONG).show()
        }
    }

    /** Release filler data, deactivate Device Admin (turns off uninstall protection), then ask the system to uninstall. */
    private fun deactivateAndUninstall() {
        lifecycleScope.launch {
            try {
                viewModel.releaseForUninstall()
            } catch (_: Exception) {
            }
            AdminReceiver.deactivate(this@MainActivity)
            adminActive = AdminReceiver.isActive(this@MainActivity)
            try {
                startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))
            } catch (e: Exception) {
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                }
            }
        }
    }

    companion object {
        const val ACTION_QUICK_EXPAND = "com.memexpand.full.action.QUICK_EXPAND"
        const val ACTION_QUICK_RELEASE = "com.memexpand.full.action.QUICK_RELEASE"
    }
}