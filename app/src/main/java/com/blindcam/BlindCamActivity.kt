package com.blindcam

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blindcam.haptic.HapticController
import com.blindcam.service.BlindRecordingService
import com.blindcam.service.RecordingStateHolder
import com.blindcam.ui.BlindCamDashboard
import com.blindcam.ui.BlindModeOverlay
import com.blindcam.ui.theme.BlindCamTheme

class BlindCamActivity : ComponentActivity() {

    private var isBlindModeActive by mutableStateOf(false)
    private var selectedLens by mutableIntStateOf(CameraSelector.LENS_FACING_BACK)
    private var selectedQuality by mutableStateOf("FHD")
    private var isAudioEnabled by mutableStateOf(true)
    private var zoomLevel by mutableFloatStateOf(0f)
    private var isIgnoringBatteryOptimizations by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        checkBatteryOptimizationStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Prevent OS from sleeping or suspending camera pipelines
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Enable edge-to-edge drawing so Chassis extends behind system bars
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        applyBlindModeWindowAttributes(false)

        requestRequiredPermissions()
        checkBatteryOptimizationStatus()

        setContent {
            BlindCamTheme {
                val recordingState by RecordingStateHolder.state.collectAsStateWithLifecycle()

                // Intercept back gesture during Blind Mode to prevent accidental app dismiss
                BackHandler(enabled = isBlindModeActive) {
                    exitBlindMode()
                }

                AnimatedContent(
                    targetState = isBlindModeActive,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "BlindSurfaceTransition"
                ) { isBlind ->
                    if (isBlind) {
                        BlindModeOverlay(
                            onExitBlindMode = { exitBlindMode() },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        BlindCamDashboard(
                            recordingState = recordingState,
                            selectedLens = selectedLens,
                            onLensChanged = { selectedLens = it },
                            selectedQuality = selectedQuality,
                            onQualityChanged = { selectedQuality = it },
                            isAudioEnabled = isAudioEnabled,
                            onAudioToggled = { isAudioEnabled = it },
                            zoomLevel = zoomLevel,
                            onZoomChanged = { newZoom ->
                                zoomLevel = newZoom
                                if (RecordingStateHolder.isRecording()) {
                                    updateZoom(newZoom)
                                }
                            },
                            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                            onRequestBatteryOptimizationExemption = { requestBatteryOptimizationExemption() },
                            onStartRecording = { startRecording() },
                            onStopRecording = { stopRecording() },
                            onEnterBlindMode = { enterBlindMode() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkBatteryOptimizationStatus()
    }

    private fun enterBlindMode() {
        isBlindModeActive = true
        applyBlindModeWindowAttributes(true)

        // Automatically start recording upon entering Blind Mode if not already active
        if (!RecordingStateHolder.isRecording()) {
            startRecording()
        } else {
            HapticController.pulseRecordingStarted(this)
        }
    }

    private fun exitBlindMode() {
        isBlindModeActive = false
        HapticController.pulseRecordingStopped(this)
        applyBlindModeWindowAttributes(false)
    }

    private fun applyBlindModeWindowAttributes(enable: Boolean) {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)

        if (enable) {
            // Force hardware brightness to absolute minimum (0.01f)
            val params = window.attributes
            params.screenBrightness = 0.01f
            window.attributes = params

            // Completely hide status and navigation bars with transient swipe behavior
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            windowInsetsController.isAppearanceLightStatusBars = false
            windowInsetsController.isAppearanceLightNavigationBars = false
        } else {
            // Restore default automatic system brightness
            val params = window.attributes
            params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = params

            // Restore status and navigation bars
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
            // Light ceramic chassis background requires dark icons on status and navigation bars
            windowInsetsController.isAppearanceLightStatusBars = true
            windowInsetsController.isAppearanceLightNavigationBars = true
        }
    }

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestRequiredPermissions()
            HapticController.buzzWarning(this)
            return
        }
        val serviceIntent = Intent(this, BlindRecordingService::class.java).apply {
            action = BlindRecordingService.ACTION_START_RECORDING
            putExtra(BlindRecordingService.EXTRA_LENS_FACING, selectedLens)
            putExtra(BlindRecordingService.EXTRA_QUALITY, selectedQuality)
            putExtra(BlindRecordingService.EXTRA_AUDIO, isAudioEnabled)
            putExtra(BlindRecordingService.EXTRA_ZOOM_LINEAR, zoomLevel)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
    }

    private fun updateZoom(zoom: Float) {
        val serviceIntent = Intent(this, BlindRecordingService::class.java).apply {
            action = BlindRecordingService.ACTION_SET_ZOOM
            putExtra(BlindRecordingService.EXTRA_ZOOM_LINEAR, zoom)
        }
        startService(serviceIntent)
    }

    private fun stopRecording() {
        val serviceIntent = Intent(this, BlindRecordingService::class.java).apply {
            action = BlindRecordingService.ACTION_STOP_RECORDING
        }
        startService(serviceIntent)
    }

    private fun toggleRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestRequiredPermissions()
            HapticController.buzzWarning(this)
            return
        }
        val serviceIntent = Intent(this, BlindRecordingService::class.java).apply {
            action = BlindRecordingService.ACTION_TOGGLE_RECORDING
            putExtra(BlindRecordingService.EXTRA_LENS_FACING, selectedLens)
            putExtra(BlindRecordingService.EXTRA_QUALITY, selectedQuality)
            putExtra(BlindRecordingService.EXTRA_AUDIO, isAudioEnabled)
            putExtra(BlindRecordingService.EXTRA_ZOOM_LINEAR, zoomLevel)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
    }

    /**
     * Intercept hardware volume keys to trigger recording without waking system volume overlay.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            toggleRecording()
            return true // Consume key event to suppress system volume slider HUD
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            return true // Consume key-up so OEMs do not emit volume feedback beep
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun requestRequiredPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun checkBatteryOptimizationStatus() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isIgnoringBatteryOptimizations = powerManager?.isIgnoringBatteryOptimizations(packageName) ?: true
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryOptimizationExemption() {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Exception) {
            // Fallback for custom vendor ROMs
            val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            startActivity(fallbackIntent)
        }
    }
}
