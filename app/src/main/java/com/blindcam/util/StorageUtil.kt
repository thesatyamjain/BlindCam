package com.blindcam.util

import android.os.Environment
import android.os.StatFs
import java.util.Locale

object StorageUtil {
    // 200 MB threshold to prevent device freeze or camera buffer failure
    const val MIN_STORAGE_THRESHOLD_BYTES: Long = 200L * 1024L * 1024L

    fun getAvailableStorageBytes(): Long {
        return try {
            val path = Environment.getExternalStorageDirectory().path
            val stat = StatFs(path)
            stat.availableBytes
        } catch (_: Exception) {
            0L
        }
    }

    fun getTotalStorageBytes(): Long {
        return try {
            val path = Environment.getExternalStorageDirectory().path
            val stat = StatFs(path)
            stat.totalBytes
        } catch (_: Exception) {
            0L
        }
    }

    fun isStorageSufficient(availableBytes: Long = getAvailableStorageBytes()): Boolean {
        return availableBytes >= MIN_STORAGE_THRESHOLD_BYTES
    }

    fun formatBytes(bytes: Long): String {
        val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) {
            String.format(Locale.US, "%.1f GB", gb)
        } else {
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            String.format(Locale.US, "%.0f MB", mb)
        }
    }
}
