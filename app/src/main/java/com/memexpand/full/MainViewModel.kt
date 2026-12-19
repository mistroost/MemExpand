package com.memexpand.full

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Phase { IDLE, SCANNING, EXPANDING }

data class ResultInfo(
    val kind: ExpandResult.Kind,
    val title: String,
    val message: String
)

data class UiState(
    val stats: StorageStats = StorageStats(0L, 0L),
    val fillBytes: Long = 0L,
    val apkBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val phase: Phase = Phase.IDLE,
    val scanResult: StorageStats? = null,
    val showRiskDialog: Boolean = false,
    val progressWritten: Long = 0L,
    val progressTarget: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val result: ResultInfo? = null,
    val lastRefreshMs: Long = 0L,
    val preflight: PreflightInfo? = null,
    val releasing: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsStore = SettingsStore(app)
    val settings: StateFlow<AppSettings> = settingsStore.settings

    private val historyStore = HistoryStore(app)
    val history: StateFlow<List<HistoryEntry>> = historyStore.entries

    private val _ui = MutableStateFlow(
        UiState(
            stats = StorageManager.stats(),
            fillBytes = StorageManager.fillBytes(app),
            lastRefreshMs = System.currentTimeMillis()
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var workJob: Job? = null
    private var expandStartMs = 0L

    init {
        refresh()
    }

    // ------------------------------------------------------------------ settings / history

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsStore.update(transform)
    }

    fun clearHistory() {
        historyStore.clear()
    }

    // ------------------------------------------------------------------ storage refresh

    /** Re-read storage numbers (foreground resume, pull refresh or periodic auto refresh). */
    fun refresh() {
        val app = getApplication<Application>()
        val stats = StorageManager.stats()
        val fill = StorageManager.fillBytes(app)
        _ui.update { s ->
            if (s.phase == Phase.EXPANDING && s.progressTarget > 0L) s
            else s.copy(stats = stats, fillBytes = fill, lastRefreshMs = System.currentTimeMillis())
        }
        if (_ui.value.apkBytes == 0L) {
            viewModelScope.launch {
                val (apk, cache) = withContext(Dispatchers.IO) { StorageManager.appSizes(app) }
                _ui.update { s -> s.copy(apkBytes = apk, cacheBytes = cache) }
            }
        }
    }

    // ------------------------------------------------------------------ expand flow

    /** Step 1: scan the remaining free memory, then present the scan result. */
    fun startScan() {
        if (_ui.value.phase != Phase.IDLE) return
        _ui.update { it.copy(phase = Phase.SCANNING, scanResult = null) }
        workJob = viewModelScope.launch {
            delay(1500)
            val stats = withContext(Dispatchers.IO) { StorageManager.stats() }
            _ui.update {
                it.copy(
                    phase = Phase.IDLE,
                    stats = stats,
                    scanResult = stats,
                    lastRefreshMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun dismissScan() {
        _ui.update { it.copy(scanResult = null) }
    }

    /** Step 2: after the scan result, show the risk consent dialog. */
    fun continueToRisk() {
        val scan = _ui.value.scanResult ?: return
        _ui.update { it.copy(scanResult = null, stats = scan, showRiskDialog = true) }
    }

    fun dismissRisk() {
        _ui.update { it.copy(showRiskDialog = false) }
    }

    /** Called after the user ticked "accept risk" and confirmed. Runs pre-flight checks first. */
    fun confirmRisk() {
        val app = getApplication<Application>()
        val settingsNow = settingsStore.settings.value
        val fresh = StorageManager.stats()
        val targetBytes = StorageManager.computeFillTarget(fresh, settingsNow.targetPercent, settingsNow.reserve.bytes)
        val pre = if (settingsNow.preflightCheck) Preflight.check(app, fresh, targetBytes) else null
        if (pre != null) {
            _ui.update { it.copy(showRiskDialog = false, stats = fresh, preflight = pre) }
        } else {
            _ui.update { it.copy(showRiskDialog = false) }
            startExpandInternal()
        }
    }

    fun dismissPreflight() {
        _ui.update { it.copy(preflight = null) }
    }

    /** User chose "仍要扩容" on a non-blocking pre-flight warning. */
    fun proceedAfterPreflight() {
        val info = _ui.value.preflight ?: return
        _ui.update { it.copy(preflight = null) }
        if (!info.blocking) startExpandInternal()
    }

    private fun startExpandInternal() {
        if (_ui.value.phase != Phase.IDLE) return
        val app = getApplication<Application>()
        val settingsNow = settingsStore.settings.value
        val reserve = settingsNow.reserve.bytes
        val fresh = StorageManager.stats()
        val targetBytes = StorageManager.computeFillTarget(fresh, settingsNow.targetPercent, reserve)

        // Nothing meaningful to fill: already at/above the requested level.
        if (targetBytes <= 0L) {
            _ui.update {
                it.copy(
                    stats = fresh,
                    lastRefreshMs = System.currentTimeMillis(),
                    result = ResultInfo(
                        ExpandResult.Kind.STOPPED,
                        "无需再次扩容",
                        "当前存储占用率 ${percentText(fresh.usedFraction)}，已达到目标 ${settingsNow.targetPercent}%（或剩余空间已在保留范围内），无需再次扩容。"
                    )
                )
            }
            return
        }

        _ui.update {
            it.copy(
                showRiskDialog = false,
                preflight = null,
                phase = Phase.EXPANDING,
                progressWritten = 0L,
                progressTarget = targetBytes,
                speedBytesPerSec = 0L,
                result = null,
                stats = fresh
            )
        }
        expandStartMs = System.currentTimeMillis()

        workJob = viewModelScope.launch {
            try {
                val res = StorageManager.expand(app, targetBytes) { written, target, speed ->
                    _ui.update { s ->
                        if (s.phase == Phase.EXPANDING) s.copy(
                            progressWritten = written,
                            progressTarget = target,
                            speedBytesPerSec = speed
                        ) else s
                    }
                }
                val stats = withContext(Dispatchers.IO) { StorageManager.stats() }
                val fill = StorageManager.fillBytes(app)
                val result: ResultInfo
                if (res.kind == ExpandResult.Kind.SUCCESS) {
                    settingsStore.update {
                        it.copy(lastSpeedBps = res.avgSpeedBps, lastFillReserveBytes = reserve)
                    }
                    historyStore.add(
                        HistoryEntry(
                            timeMs = System.currentTimeMillis(),
                            type = HistoryType.EXPAND,
                            sizeBytes = res.writtenBytes,
                            durationMs = res.durationMs,
                            note = "平均速度 ${formatSpeed(res.avgSpeedBps)}"
                        )
                    )
                    result = ResultInfo(
                        ExpandResult.Kind.SUCCESS,
                        "扩容成功",
                        "当前存储占用率 ${percentText(stats.usedFraction)}，本应用占用 ${formatBytes(res.writtenBytes)}，耗时 ${formatDuration(res.durationMs)}。"
                    )
                } else {
                    historyStore.add(
                        HistoryEntry(
                            timeMs = System.currentTimeMillis(),
                            type = HistoryType.FAILED,
                            sizeBytes = res.writtenBytes,
                            durationMs = res.durationMs,
                            note = "剩余可用 ${formatBytes(res.freeBytesAfter)}"
                        )
                    )
                    result = ResultInfo(
                        ExpandResult.Kind.FAILED,
                        "扩容未完成",
                        "已占用 ${formatBytes(res.writtenBytes)}，可用空间仍有 ${formatBytes(res.freeBytesAfter)}，请重试一次。"
                    )
                }
                _ui.update {
                    it.copy(
                        phase = Phase.IDLE,
                        stats = stats,
                        fillBytes = fill,
                        progressWritten = 0L,
                        progressTarget = 0L,
                        speedBytesPerSec = 0L,
                        result = result,
                        lastRefreshMs = System.currentTimeMillis()
                    )
                }
            } catch (e: CancellationException) {
                val lastWritten = _ui.value.progressWritten
                val elapsed = (System.currentTimeMillis() - expandStartMs).coerceAtLeast(0L)
                withContext(NonCancellable) {
                    val stats = withContext(Dispatchers.IO) { StorageManager.stats() }
                    val fill = StorageManager.fillBytes(app)
                    settingsStore.update { it.copy(lastFillReserveBytes = -1L) }
                    historyStore.add(
                        HistoryEntry(
                            timeMs = System.currentTimeMillis(),
                            type = HistoryType.STOPPED,
                            sizeBytes = lastWritten,
                            durationMs = elapsed,
                            note = "已自动释放本次写入的空间"
                        )
                    )
                    _ui.update {
                        it.copy(
                            phase = Phase.IDLE,
                            stats = stats,
                            fillBytes = fill,
                            progressWritten = 0L,
                            progressTarget = 0L,
                            speedBytesPerSec = 0L,
                            lastRefreshMs = System.currentTimeMillis(),
                            result = ResultInfo(
                                ExpandResult.Kind.STOPPED,
                                "已停止扩容",
                                "已释放本次占用的 ${formatBytes(lastWritten)} 空间，存储占用恢复原状。"
                            )
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                val elapsed = (System.currentTimeMillis() - expandStartMs).coerceAtLeast(0L)
                withContext(NonCancellable) {
                    val stats = withContext(Dispatchers.IO) { StorageManager.stats() }
                    val fill = StorageManager.fillBytes(app)
                    historyStore.add(
                        HistoryEntry(
                            timeMs = System.currentTimeMillis(),
                            type = HistoryType.FAILED,
                            sizeBytes = fill,
                            durationMs = elapsed,
                            note = e.message ?: "未知错误"
                        )
                    )
                    _ui.update {
                        it.copy(
                            phase = Phase.IDLE,
                            stats = stats,
                            fillBytes = fill,
                            progressWritten = 0L,
                            progressTarget = 0L,
                            speedBytesPerSec = 0L,
                            lastRefreshMs = System.currentTimeMillis(),
                            result = ResultInfo(
                                ExpandResult.Kind.FAILED,
                                "扩容未完成",
                                "扩容过程中出现问题：${e.message ?: "未知错误"}"
                            )
                        )
                    }
                }
            }
        }
    }

    /** Stop an in-progress expansion and delete what was written. */
    fun cancelExpand() {
        if (_ui.value.phase != Phase.EXPANDING) return
        workJob?.cancel()
    }

    /** Delete the filler file and restore the original free space. */
    fun releaseSpace() {
        if (_ui.value.phase != Phase.IDLE || _ui.value.releasing) return
        val app = getApplication<Application>()
        val beforeBytes = _ui.value.fillBytes
        val startMs = System.currentTimeMillis()
        _ui.update { it.copy(releasing = true) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { StorageManager.release(app) }
            val stats = withContext(Dispatchers.IO) { StorageManager.stats() }
            val fill = StorageManager.fillBytes(app)
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            if (ok && fill == 0L) {
                settingsStore.update { it.copy(lastFillReserveBytes = -1L) }
                historyStore.add(
                    HistoryEntry(
                        timeMs = System.currentTimeMillis(),
                        type = HistoryType.RELEASE,
                        sizeBytes = beforeBytes,
                        durationMs = elapsed,
                        note = "存储占用恢复原状"
                    )
                )
                _ui.update {
                    it.copy(
                        releasing = false,
                        stats = stats,
                        fillBytes = fill,
                        lastRefreshMs = System.currentTimeMillis(),
                        result = ResultInfo(
                            ExpandResult.Kind.STOPPED,
                            "空间已释放",
                            "已释放 ${formatBytes(beforeBytes)} 空间，存储占用恢复原状。"
                        )
                    )
                }
            } else {
                _ui.update {
                    it.copy(
                        releasing = false,
                        stats = stats,
                        fillBytes = fill,
                        lastRefreshMs = System.currentTimeMillis(),
                        result = ResultInfo(
                            ExpandResult.Kind.FAILED,
                            "释放失败",
                            "无法删除扩容文件，请前往系统设置清理本应用数据。"
                        )
                    )
                }
            }
        }
    }

    fun dismissResult() {
        _ui.update { it.copy(result = null) }
    }

    /** Best-effort cleanup before the app uninstalls itself. */
    suspend fun releaseForUninstall() {
        val app = getApplication<Application>()
        withContext(Dispatchers.IO) { StorageManager.release(app) }
    }
}