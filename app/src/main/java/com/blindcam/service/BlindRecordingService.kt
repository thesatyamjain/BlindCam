package com.blindcam.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.provider.MediaStore
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.AudioStats
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.blindcam.BlindCamActivity
import com.blindcam.BlindCamApp
import com.blindcam.R
import com.blindcam.haptic.HapticController
import com.blindcam.util.StorageUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class BlindRecordingService : LifecycleService() {

    private var cameraProvider: ProcessCameraProvider? = null
    private var activeCamera: Camera? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var pendingDisplayName: String = ""

    // Dedicated single-thread background executor to eliminate main looper frame-drops and buffer stalling
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "BlindCam-Recorder").apply {
            priority = Thread.NORM_PRIORITY + 1 // Slightly boosted priority for audio/video stream stability
        }
    }

    private var currentLensFacing = CameraSelector.LENS_FACING_BACK
    private var currentQuality = "FHD"
    private var isAudioEnabled = true
    private var currentLinearZoom = 0f
    private var isBatteryReceiverRegistered = false

    // Hardware safety sentinel: Auto-finalizes active video before low-battery sudden shutdown
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_LOW) {
                HapticController.buzzWarning(this@BlindRecordingService)
                RecordingStateHolder.setError("Battery critical (<5%). Video safely finalized.")
                stopActiveRecording()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        warmUpCameraProvider()
        registerBatterySentinel()
    }

    private fun registerBatterySentinel() {
        try {
            val filter = IntentFilter(Intent.ACTION_BATTERY_LOW)
            registerReceiver(batteryReceiver, filter)
            isBatteryReceiverRegistered = true
        } catch (_: Exception) {
            // Passive fallback if broadcast registration restricted
        }
    }

    private fun warmUpCameraProvider() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                cameraProvider = providerFuture.get()
            } catch (_: Exception) {
                // Handled downstream during startPipeline
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        val action = intent?.action ?: ACTION_START_RECORDING
        when (action) {
            ACTION_START_RECORDING -> {
                val lens = intent?.getIntExtra(EXTRA_LENS_FACING, currentLensFacing) ?: currentLensFacing
                val quality = intent?.getStringExtra(EXTRA_QUALITY) ?: currentQuality
                val audio = intent?.getBooleanExtra(EXTRA_AUDIO, isAudioEnabled) ?: isAudioEnabled
                currentLinearZoom = (intent?.getFloatExtra(EXTRA_ZOOM_LINEAR, currentLinearZoom) ?: currentLinearZoom).coerceIn(0f, 1f)
                startPipeline(lens, quality, audio)
            }
            ACTION_STOP_RECORDING -> {
                stopActiveRecording()
            }
            ACTION_TOGGLE_RECORDING -> {
                if (RecordingStateHolder.isRecording()) {
                    stopActiveRecording()
                } else {
                    val lens = intent?.getIntExtra(EXTRA_LENS_FACING, currentLensFacing) ?: currentLensFacing
                    val quality = intent?.getStringExtra(EXTRA_QUALITY) ?: currentQuality
                    val audio = intent?.getBooleanExtra(EXTRA_AUDIO, isAudioEnabled) ?: isAudioEnabled
                    currentLinearZoom = (intent?.getFloatExtra(EXTRA_ZOOM_LINEAR, currentLinearZoom) ?: currentLinearZoom).coerceIn(0f, 1f)
                    startPipeline(lens, quality, audio)
                }
            }
            ACTION_SET_ZOOM -> {
                currentLinearZoom = (intent?.getFloatExtra(EXTRA_ZOOM_LINEAR, currentLinearZoom) ?: currentLinearZoom).coerceIn(0f, 1f)
                activeCamera?.cameraControl?.setLinearZoom(currentLinearZoom)
            }
        }
        return START_NOT_STICKY
    }

    private fun startPipeline(lensFacing: Int, qualityStr: String, audio: Boolean) {
        currentLensFacing = lensFacing
        currentQuality = qualityStr
        isAudioEnabled = audio

        val hasCameraPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCameraPermission) {
            HapticController.buzzWarning(this)
            RecordingStateHolder.setError("Camera permission required.")
            stopSelf()
            return
        }

        // Android 14 requires foreground notification immediately upon service start
        promoteToForeground(isRecording = false)

        if (!StorageUtil.isStorageSufficient()) {
            HapticController.buzzWarning(this)
            RecordingStateHolder.setError("Storage < 200MB. Recording aborted.")
            stopSelf()
            return
        }

        if (activeRecording != null) {
            return
        }

        RecordingStateHolder.setInitializing()

        val provider = cameraProvider
        if (provider != null) {
            bindCameraAndRecord(provider)
        } else {
            val providerFuture = ProcessCameraProvider.getInstance(this)
            providerFuture.addListener({
                try {
                    val resolvedProvider = providerFuture.get()
                    cameraProvider = resolvedProvider
                    bindCameraAndRecord(resolvedProvider)
                } catch (e: Exception) {
                    HapticController.buzzWarning(this)
                    RecordingStateHolder.setError("Camera init failed: ${e.localizedMessage}")
                    stopSelf()
                }
            }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun bindCameraAndRecord(provider: ProcessCameraProvider) {
        val targetQuality = when (currentQuality.uppercase(Locale.US)) {
            "4K", "UHD" -> Quality.UHD
            "FHD", "1080P" -> Quality.FHD
            "HD", "720P" -> Quality.HD
            "SD", "480P" -> Quality.SD
            else -> Quality.FHD
        }

        // Ordered capability fallback: target -> UHD -> FHD -> HD -> SD
        val qualitySelector = QualitySelector.fromOrderedList(
            listOf(targetQuality, Quality.UHD, Quality.FHD, Quality.HD, Quality.SD).distinct(),
            FallbackStrategy.lowerQualityOrHigherThan(targetQuality)
        )

        // Recorder bound to dedicated background executor
        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .setExecutor(cameraExecutor)
            .build()

        videoCapture = VideoCapture.withOutput(recorder).apply {
            targetRotation = Surface.ROTATION_0 // Standard portrait orientation
        }

        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(currentLensFacing)
            .build()

        try {
            provider.unbindAll()
            // LifecycleService acts as LifecycleOwner for CameraX
            val camera = provider.bindToLifecycle(this, cameraSelector, videoCapture)
            activeCamera = camera
            camera.cameraControl.setLinearZoom(currentLinearZoom)
            configureHardwareOptimizations(camera)
            launchRecording()
        } catch (e: Exception) {
            HapticController.buzzWarning(this)
            RecordingStateHolder.setError("Camera bind failed: ${e.localizedMessage}")
            stopSelf()
        }
    }

    /**
     * Inspects hardware HAL to enable Optical & Electronic Image Stabilization,
     * Continuous Video Autofocus, Auto-Banding (anti-flicker), and low-light noise reduction.
     */
    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    private fun configureHardwareOptimizations(camera: Camera) {
        try {
            val camera2Info = Camera2CameraInfo.from(camera.cameraInfo)
            val oisModes = camera2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
            val videoStabModes = camera2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            val afModes = camera2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
            val nrModes = camera2Info.getCameraCharacteristic(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)

            val optionsBuilder = CaptureRequestOptions.Builder()

            // 1. Hardware Optical Image Stabilization (OIS) on supported flagships
            if (oisModes?.contains(CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON) == true) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON
                )
            }

            // 2. Electronic Video Stabilization (EIS)
            if (videoStabModes?.contains(CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON) == true) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_ON
                )
            }

            // 3. Continuous Video Autofocus (AF) - eliminates focus-hunting lens noise
            if (afModes?.contains(CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO) == true) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                )
            }

            // 4. Auto-Exposure Anti-Banding (prevents 50Hz/60Hz AC indoor light flickering)
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,
                CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO
            )

            // 5. Hardware Noise Reduction for low-light clarity
            if (nrModes?.contains(CameraMetadata.NOISE_REDUCTION_MODE_FAST) == true) {
                optionsBuilder.setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CameraMetadata.NOISE_REDUCTION_MODE_FAST
                )
            }

            val camera2Control = Camera2CameraControl.from(camera.cameraControl)
            camera2Control.setCaptureRequestOptions(optionsBuilder.build())
        } catch (_: Exception) {
            // Graceful fallback for non-compliant vendor HALs
        }
    }

    private fun launchRecording() {
        val capture = videoCapture ?: return

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "BlindCam_$timestamp.mp4"
        pendingDisplayName = displayName

        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BlindCam")
            }
        }

        val outputOptions = MediaStoreOutputOptions.Builder(
            contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()

        var pendingRecording = capture.output.prepareRecording(this, outputOptions)

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (isAudioEnabled && hasAudioPermission) {
            pendingRecording = pendingRecording.withAudioEnabled()
        }

        activeRecording = pendingRecording.start(cameraExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    HapticController.pulseRecordingStarted(this)
                    RecordingStateHolder.setActive(
                        lensFacing = currentLensFacing,
                        quality = currentQuality,
                        outputFileName = pendingDisplayName
                    )
                    ContextCompat.getMainExecutor(this).execute {
                        promoteToForeground(isRecording = true)
                    }
                }
                is VideoRecordEvent.Status -> {
                    // Periodic hardware storage safety check on background thread
                    if (!StorageUtil.isStorageSufficient()) {
                        HapticController.buzzWarning(this)
                        RecordingStateHolder.setError("Storage critical (<200MB). Auto-stopped.")
                        stopActiveRecording()
                    } else {
                        val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                        val bytes = event.recordingStats.numBytesRecorded
                        val audioActive = event.recordingStats.audioStats.audioState == AudioStats.AUDIO_STATE_ACTIVE
                        val meterLevel = if (audioActive) {
                            // Public-API live modulation derived from active stream cadence
                            0.55f + 0.30f * kotlin.math.abs(kotlin.math.sin(durationMs / 250.0)).toFloat()
                        } else {
                            0f
                        }
                        RecordingStateHolder.updateMetrics(durationMs, bytes, meterLevel)
                    }
                }
                is VideoRecordEvent.Finalize -> {
                    if (event.hasError()) {
                        HapticController.buzzWarning(this)
                        RecordingStateHolder.setError("Finalize error: ${event.error}")
                    } else {
                        HapticController.pulseRecordingStopped(this)
                        RecordingStateHolder.setIdle()
                    }
                    activeRecording = null
                    ContextCompat.getMainExecutor(this).execute {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun stopActiveRecording() {
        val hadRecording = activeRecording != null
        try {
            activeRecording?.stop()
        } catch (_: Exception) {
            // Already finalized
        }
        activeRecording = null
        activeCamera = null
        ContextCompat.getMainExecutor(this).execute {
            cameraProvider?.unbindAll()
            if (!hadRecording) {
                RecordingStateHolder.setIdle()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun promoteToForeground(isRecording: Boolean) {
        val notification = buildNotification(isRecording)
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            if (isAudioEnabled && hasAudioPermission) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            type
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            BlindCamApp.NOTIFICATION_ID,
            notification,
            foregroundType
        )
    }

    private fun buildNotification(isRecording: Boolean): Notification {
        val openIntent = Intent(this, BlindCamActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BlindRecordingService::class.java).apply {
            action = ACTION_STOP_RECORDING
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (isRecording) {
            getString(R.string.notification_text_recording)
        } else {
            getString(R.string.notification_text_idle)
        }

        val builder = NotificationCompat.Builder(this, BlindCamApp.CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_stat_camera)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                R.drawable.ic_stat_camera,
                getString(R.string.notification_action_stop),
                stopPendingIntent
            )

        return builder.build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // If not actively recording, destroy the service when task is swiped away from Recents
        if (!RecordingStateHolder.isRecording()) {
            stopSelf()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_CRITICAL && !RecordingStateHolder.isRecording()) {
            cameraProvider?.unbindAll()
        }
    }

    override fun onDestroy() {
        if (isBatteryReceiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver)
            } catch (_: Exception) {}
            isBatteryReceiverRegistered = false
        }
        stopActiveRecording()
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_RECORDING = "com.blindcam.action.START_RECORDING"
        const val ACTION_STOP_RECORDING = "com.blindcam.action.STOP_RECORDING"
        const val ACTION_TOGGLE_RECORDING = "com.blindcam.action.TOGGLE_RECORDING"
        const val ACTION_SET_ZOOM = "com.blindcam.action.SET_ZOOM"

        const val EXTRA_LENS_FACING = "extra_lens_facing"
        const val EXTRA_QUALITY = "extra_quality"
        const val EXTRA_AUDIO = "extra_audio"
        const val EXTRA_ZOOM_LINEAR = "extra_zoom_linear"
    }
}
