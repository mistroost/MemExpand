package com.memexpand.full

/**
 * Thin JNI bridge for fast block pre-allocation (fallocate).
 * The native library is optional: when it cannot be loaded the app silently falls back
 * to the multi-stream writer in [StorageManager].
 */
object FastFill {

    private var loadTried = false
    private var loaded = false

    @JvmStatic
    private external fun nativeFallocate(fd: Int, mode: Int, offset: Long, length: Long): Int

    val available: Boolean
        get() {
            ensureLoaded()
            return loaded
        }

    @Synchronized
    private fun ensureLoaded() {
        if (loadTried) return
        loadTried = true
        loaded = try {
            System.loadLibrary("fastfill")
            true
        } catch (t: Throwable) {
            false
        }
    }

    /** Returns 0 on success, or a negative errno value on failure. */
    fun fallocate(fd: Int, offset: Long, length: Long, mode: Int = 0): Int {
        if (!available) return -38 // ENOSYS
        return try {
            nativeFallocate(fd, mode, offset, length)
        } catch (t: Throwable) {
            -1
        }
    }
}