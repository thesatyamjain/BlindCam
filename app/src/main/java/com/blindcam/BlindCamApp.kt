package com.blindcam

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.camera.lifecycle.ProcessCameraProvider

class BlindCamApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        prewarmCameraX()
    }

    private fun prewarmCameraX() {
        // Pre-warm CameraX provider asynchronously on app launch to eliminate 500-800ms camera binder stall
        try {
            ProcessCameraProvider.getInstance(this)
        } catch (_: Exception) {
            // Graceful fallback if camera HAL is busy
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW // Low priority for discreet background persistence
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "blindcam_recording_channel"
        const val NOTIFICATION_ID = 4040
    }
}
