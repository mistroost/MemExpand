package com.memexpand.full

import android.content.Context
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

data class StorageStats(
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f
        else (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)

    /** True when the data partition is effectively full (free space below the threshold). */
    val isFull: Boolean get() = freeBytes <= FULL_THRESHOLD_BYTES

    companion object {
        const val FULL_THRESHOLD_BYTES = 8L * 1024 * 1024
    }
}

data class ExpandResult(
    val kind: Kind,
    val writtenBytes: Long,
    val freeBytesAfter: Long,
    val durationMs: Long = 0L,
    val avgSpeedBps: Long = 0L
) {
    enum class Kind { SUCCESS, STOPPED, FAILED }
}

object StorageManager {
    const val FILL_FILE_NAME = "storage_expand_fill.bin"

    /** Every filler file shares this prefix so they can be summed and deleted together. */
    private const val FILL_PREFIX = "storage_expand_fill"

    // ---- fallocate engine (near-instant block reservation, no data copy) ----
    private const val FALLOC_PROBE_BYTES = 64L * 1024 * 1024
    private const val FALLOC_PROBE_LIMIT_NS = 900_000_000L // 64MB must finish within 0.9s, otherwise use writer
    private const val FALLOC_STEP_BYTES = 1024L * 1024 * 1024

    // ---- parallel zero-writer fallback engine ----
    private const val WRITE_CHUNK_BYTES = 16 * 1024 * 1024
    private const val MAX_WRITERS = 4
    private const val REPORT_INTERVAL_NS = 100_000_000L

    fun fillFile(context: Context): File = File(context.filesDir, FILL_FILE_NAME)

    private fun fillFiles(context: Context): List<File> {
        return try {
            val dir = context.filesDir ?: return emptyList()
            dir.listFiles { f -> f.isFile && f.name.startsWith(FILL_PREFIX) }?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun fillBytes(context: Context): Long {
        return try {
            fillFiles(context).sumOf { f ->
                try {
                    f.length()
                } catch (e: Exception) {
                    0L
                }
            }
        } catch (e: Exception) {
            0L
        }
    }

    /** Scan the data partition (the phone's built-in storage). */
    fun stats(): StorageStats {
        return try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            StorageStats(stat.totalBytes, stat.availableBytes)
        } catch (e: Exception) {
            try {
                val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
                StorageStats(stat.totalBytes, stat.availableBytes)
            } catch (e2: Exception) {
                StorageStats(0L, 0L)
            }
        }
    }

    /** Size of the installed APK and of the app's cache directory. */
    fun appSizes(context: Context): Pair<Long, Long> {
        var apk = 0L
        try {
            apk = File(context.applicationInfo.sourceDir).length()
        } catch (_: Exception) {
        }
        var cache = 0L
        try {
            cache = dirSize(context.cacheDir)
        } catch (_: Exception) {
        }
        return apk to cache
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        var guard = 0
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty() && guard < 2000) {
            guard++
            val f = stack.removeLast()
            if (f.isDirectory) {
                f.listFiles()?.forEach { stack.add(it) }
            } else {
                total += f.length()
            }
        }
        return total
    }

    /**
     * How many bytes this app should occupy to bring the usage up to [targetPercent],
     * never eating into the safety reserve and never exceeding the free space.
     */
    fun computeFillTarget(stats: StorageStats, targetPercent: Int, reserveBytes: Long): Long {
        if (stats.totalBytes <= 0L) return 0L
        val pct = targetPercent.coerceIn(1, 100)
        val desiredUsed = (stats.totalBytes.toDouble() * pct / 100.0).toLong()
        val needed = desiredUsed - stats.usedBytes
        if (needed <= 0L) return 0L
        val maxFill = (stats.freeBytes - reserveBytes.coerceAtLeast(0L)).coerceAtLeast(0L)
        return minOf(needed, maxFill)
    }

    private fun cleanupFillFiles(context: Context) {
        for (f in fillFiles(context)) {
            try {
                if (f.exists()) f.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun buildResult(
        length: Long,
        after: StorageStats,
        startMs: Long,
        target: Long,
        onProgress: (written: Long, target: Long, bytesPerSec: Long) -> Unit
    ): ExpandResult {
        onProgress(length, target, 0L)
        // Success when everything requested was allocated, or the disk actually ran full
        // (the remaining few megabytes were eaten by other processes while writing).
        val wroteAll = length >= target - 64L * 1024
        val reachedFull = after.freeBytes <= StorageStats.FULL_THRESHOLD_BYTES
        val kind = if (wroteAll || reachedFull) ExpandResult.Kind.SUCCESS else ExpandResult.Kind.FAILED
        val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val avg = if (length > 0L) length * 1000L / duration else 0L
        return ExpandResult(kind, length, after.freeBytes, duration, avg)
    }

    /**
     * Fill [targetBytes] so the storage usage rises to the requested level.
     *
     * Speed strategy:
     *  1. Try kernel `fallocate()` block reservation in chunks. This only writes filesystem
     *     metadata (no zero data copied) and is typically several GB/s to "instant".
     *     A 64MB probe guards against filesystems where fallocate is emulated by slow zeroing.
     *  2. Otherwise fall back to up to 4 parallel streams writing 16MB zero buffers into
     *     separate files, which saturates the flash controller much better than one stream.
     */
    suspend fun expand(
        context: Context,
        targetBytes: Long,
        onProgress: (written: Long, target: Long, bytesPerSec: Long) -> Unit
    ): ExpandResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        cleanupFillFiles(context)

        val before = stats()
        val target = targetBytes.coerceAtLeast(0L)
        if (target <= 0L) {
            return@withContext ExpandResult(ExpandResult.Kind.FAILED, 0L, before.freeBytes)
        }

        // Engine 1: fast block pre-allocation.
        if (FastFill.available) {
            val fast: ExpandResult? = try {
                tryFallocate(context, target, before, startMs, onProgress)
            } catch (e: CancellationException) {
                cleanupFillFiles(context)
                throw e
            } catch (e: Exception) {
                null
            }
            if (fast != null) return@withContext fast
            cleanupFillFiles(context)
        }

        // Engine 2: parallel buffered zero writer.
        parallelWrite(context, target, startMs, onProgress)
    }

    /**
     * Engine 1. Returns null when the filesystem does not support fast fallocate,
     * or when the probe shows fallocate is emulated as slow zeroing.
     */
    private suspend fun tryFallocate(
        context: Context,
        target: Long,
        before: StorageStats,
        startMs: Long,
        onProgress: (written: Long, target: Long, bytesPerSec: Long) -> Unit
    ): ExpandResult? {
        val file = fillFile(context)
        var pfd: ParcelFileDescriptor? = null
        val startNs = System.nanoTime()
        var written = 0L
        var lastReportNs = 0L
        try {
            pfd = ParcelFileDescriptor.open(
                file,
                ParcelFileDescriptor.MODE_READ_WRITE or
                    ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE
            )
            val fd = pfd.fd
            if (fd < 0) return null

            while (written < target) {
                currentCoroutineContext().ensureActive()
                val isProbe = written == 0L
                val step = if (isProbe) minOf(FALLOC_PROBE_BYTES, target - written)
                else minOf(FALLOC_STEP_BYTES, target - written)
                val t0 = System.nanoTime()
                val err = FastFill.fallocate(fd, written, step)
                val elapsedCall = System.nanoTime() - t0
                if (err != 0) {
                    if (written == 0L) return null // unsupported / denied -> fallback
                    break // ENOSPC / EDQUOT after partial progress: evaluate what we got
                }
                if (isProbe && elapsedCall > FALLOC_PROBE_LIMIT_NS) {
                    // emulated zeroing (slow) -> let the parallel writer do the job
                    return null
                }
                written += step
                val now = System.nanoTime()
                if (now - lastReportNs >= REPORT_INTERVAL_NS || written >= target) {
                    lastReportNs = now
                    val elapsedSec = ((now - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
                    onProgress(written, target, (written / elapsedSec).toLong())
                }
            }
            try {
                pfd.close()
            } catch (_: Exception) {
            }
            pfd = null

            val length = try {
                file.length()
            } catch (_: Exception) {
                written
            }
            val after = stats()
            // Guard: make sure the filesystem really counts these blocks as used space.
            if (length >= target - 64L * 1024) {
                val drop = before.freeBytes - after.freeBytes
                if (drop < target / 2 && after.freeBytes > StorageStats.FULL_THRESHOLD_BYTES) {
                    return null
                }
            }
            return buildResult(length, after, startMs, target, onProgress)
        } finally {
            try {
                pfd?.close()
            } catch (_: Exception) {
            }
        }
    }

    /** Engine 2: several streams writing zeros in parallel into separate filler files. */
    private suspend fun parallelWrite(
        context: Context,
        target: Long,
        startMs: Long,
        onProgress: (written: Long, target: Long, bytesPerSec: Long) -> Unit
    ): ExpandResult {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val byChunk = ((target + WRITE_CHUNK_BYTES - 1) / WRITE_CHUNK_BYTES).coerceAtLeast(1L).toInt()
        val writers = minOf(MAX_WRITERS, cores, byChunk).coerceAtLeast(1)

        val zeros = ByteArray(WRITE_CHUNK_BYTES)
        val totalWritten = AtomicLong(0L)
        val lastReportNs = AtomicLong(0L)
        val startNs = System.nanoTime()

        val baseShare = target / writers
        var rem = (target % writers).toInt()
        val shares = LongArray(writers) { i ->
            val extra = if (rem > 0) {
                rem--
                1L
            } else 0L
            baseShare + extra
        }
        val files = (0 until writers).map { idx ->
            File(context.filesDir, if (idx == 0) FILL_FILE_NAME else "${FILL_PREFIX}_$idx.bin")
        }

        try {
            val lengths = coroutineScope {
                val jobs = (0 until writers).map { idx ->
                    async(Dispatchers.IO) {
                        writeShare(
                            files[idx],
                            shares[idx],
                            zeros,
                            totalWritten,
                            target,
                            startNs,
                            lastReportNs,
                            onProgress
                        )
                    }
                }
                jobs.awaitAll()
            }
            var total = lengths.sum()
            val diskLength = files.sumOf { f ->
                try {
                    f.length()
                } catch (_: Exception) {
                    0L
                }
            }
            if (diskLength > total) total = diskLength
            val after = stats()
            return buildResult(total, after, startMs, target, onProgress)
        } catch (e: CancellationException) {
            cleanupFillFiles(context)
            throw e
        } catch (e: Exception) {
            val after = stats()
            return ExpandResult(
                ExpandResult.Kind.FAILED,
                totalWritten.get(),
                after.freeBytes,
                (System.currentTimeMillis() - startMs).coerceAtLeast(0L),
                0L
            )
        }
    }

    private suspend fun writeShare(
        file: File,
        shareBytes: Long,
        zeros: ByteArray,
        totalWritten: AtomicLong,
        target: Long,
        startNs: Long,
        lastReportNs: AtomicLong,
        onProgress: (written: Long, target: Long, bytesPerSec: Long) -> Unit
    ): Long {
        if (shareBytes <= 0L) return 0L
        var written = 0L
        var out: FileOutputStream? = null
        try {
            out = FileOutputStream(file)
            while (written < shareBytes) {
                currentCoroutineContext().ensureActive()
                val n = minOf(zeros.size.toLong(), shareBytes - written).toInt()
                try {
                    out.write(zeros, 0, n)
                } catch (e: IOException) {
                    // ENOSPC: the filesystem is full (background processes write too). Stop here.
                    break
                }
                written += n
                val total = totalWritten.addAndGet(n.toLong())
                val now = System.nanoTime()
                val last = lastReportNs.get()
                if (now - last >= REPORT_INTERVAL_NS && lastReportNs.compareAndSet(last, now)) {
                    val elapsedSec = ((now - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
                    onProgress(total, target, (total / elapsedSec).toLong())
                }
            }
            try {
                out.flush()
            } catch (_: IOException) {
            }
            try {
                out.fd.sync()
            } catch (_: IOException) {
            }
        } finally {
            try {
                out?.close()
            } catch (_: IOException) {
            }
        }
        return written
    }

    /** Delete every filler file and give the space back. */
    fun release(context: Context): Boolean {
        var ok = true
        for (f in fillFiles(context)) {
            try {
                if (!f.exists()) continue
                var deleted = f.delete()
                if (!deleted && f.exists()) {
                    // A second attempt after any pending stream is fully closed.
                    System.gc()
                    deleted = f.delete()
                }
                if (!deleted && f.exists()) ok = false
            } catch (e: Exception) {
                ok = false
            }
        }
        return ok
    }
}