package com.blindcam

import com.blindcam.util.StorageUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageUtilTest {

    @Test
    fun testFormatBytesMegabytes() {
        val bytes = 150L * 1024L * 1024L // 150 MB
        assertEquals("150 MB", StorageUtil.formatBytes(bytes))
    }

    @Test
    fun testFormatBytesGigabytes() {
        val bytes = (2.5 * 1024.0 * 1024.0 * 1024.0).toLong() // 2.5 GB
        assertEquals("2.5 GB", StorageUtil.formatBytes(bytes))
    }

    @Test
    fun testStorageThresholdCheck() {
        // Less than 200MB threshold
        val belowThreshold = 199L * 1024L * 1024L
        assertFalse(StorageUtil.isStorageSufficient(belowThreshold))

        // Exactly at threshold
        val atThreshold = 200L * 1024L * 1024L
        assertTrue(StorageUtil.isStorageSufficient(atThreshold))

        // Above threshold
        val aboveThreshold = 500L * 1024L * 1024L
        assertTrue(StorageUtil.isStorageSufficient(aboveThreshold))
    }
}
