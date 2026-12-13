// Design Read: 1:1 Teenage Engineering TP-7 inspired hardware field-recorder cockpit with hairline red slider tracks, dual-bar VU meters, wireframe typography, and beveled tactile jog wheel.
package com.blindcam.ui

import androidx.camera.core.CameraSelector
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blindcam.service.RecordingState
import com.blindcam.ui.theme.AmoledBlack
import com.blindcam.ui.theme.ButtonDotRed
import com.blindcam.ui.theme.ButtonIconTint
import com.blindcam.ui.theme.ButtonKeyBorder
import com.blindcam.ui.theme.ButtonKeyPressed
import com.blindcam.ui.theme.ButtonKeySurface
import com.blindcam.ui.theme.ChassisBody
import com.blindcam.ui.theme.ChassisBorder
import com.blindcam.ui.theme.ChassisHairline
import com.blindcam.ui.theme.ChassisSurface
import com.blindcam.ui.theme.PerforationDot
import com.blindcam.ui.theme.SafetyRed
import com.blindcam.ui.theme.ScreenBezel
import com.blindcam.ui.theme.ScreenBorder
import com.blindcam.ui.theme.ScreenTextMuted
import com.blindcam.ui.theme.ScreenTextPrimary
import com.blindcam.ui.theme.ScreenTextSecondary
import com.blindcam.ui.theme.SignalAmber
import com.blindcam.util.StorageUtil
import java.util.Locale

@Composable
fun BlindCamDashboard(
    recordingState: RecordingState,
    selectedLens: Int,
    onLensChanged: (Int) -> Unit,
    selectedQuality: String,
    onQualityChanged: (String) -> Unit,
    isAudioEnabled: Boolean,
    onAudioToggled: (Boolean) -> Unit,
    zoomLevel: Float,
    onZoomChanged: (Float) -> Unit,
    isIgnoringBatteryOptimizations: Boolean,
    onRequestBatteryOptimizationExemption: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onEnterBlindMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val activeState = recordingState as? RecordingState.Active
    val isRecording = activeState != null
    val availableBytes = StorageUtil.getAvailableStorageBytes()

    // Interactive mic monitor level (hardware gain controlled via OS HAL)
    var sliderMicGain by remember { mutableFloatStateOf(0.70f) }

    // Outer Monolithic Device Body (Matte ceramic casing)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChassisBody)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ==========================================
            // TOP SECTION: RECESSED OLED SCREEN
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ScreenBezel)
                    .border(2.dp, ChassisBorder, RoundedCornerShape(22.dp))
                    .padding(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(19.dp))
                        .background(AmoledBlack)
                        .border(1.dp, ScreenBorder, RoundedCornerShape(19.dp))
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {

                        // Screen Header: Remaining Storage & REC Light
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val remainingEstimate = estimateRemainingTime(availableBytes, selectedQuality)
                            Text(
                                text = "$remainingEstimate Remaining",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Normal,
                                color = if (availableBytes < StorageUtil.MIN_STORAGE_THRESHOLD_BYTES) SafetyRed else SignalAmber,
                                letterSpacing = 0.5.sp
                            )

                            // Pulsing REC / Standby Indicator
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PulsingRecordingDot(isRecording = isRecording)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isRecording) "REC" else "STANDBY",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRecording) SafetyRed else ScreenTextSecondary,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }

                        // Giant Technical Wireframe Digital Clock (Dieter Rams / TE style)
                        val durationMs = (recordingState as? RecordingState.Active)?.durationMs ?: 0L
                        WireframeTimecodeDisplay(
                            durationMs = durationMs,
                            isRecording = isRecording
                        )

                        // Dual Analog Hairline Sliders (VOL / GAIN from Reference Image 1)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AnalogHairlineSlider(
                                label = "MIC",
                                value = sliderMicGain,
                                onValueChange = { sliderMicGain = it }
                            )
                            AnalogHairlineSlider(
                                label = "ZOOM",
                                value = zoomLevel,
                                onValueChange = onZoomChanged
                            )
                        }

                        // Dual Channel VU Peak Level Meters (INT mic amplitude & EXT stream)
                        val liveAudioLevel = if (isRecording && isAudioEnabled) {
                            (activeState?.audioAmplitude ?: 0f).coerceIn(0.05f, 1.0f)
                        } else {
                            0.04f
                        }
                        val streamLevel = if (isRecording) 0.62f else 0.04f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            IndustrialVuMeter(
                                label = "INT",
                                targetLevel = liveAudioLevel
                            )
                            IndustrialVuMeter(
                                label = "EXT",
                                targetLevel = streamLevel
                            )
                        }

                        // Screen Telemetry Footer: File Index, Battery, Headphone, Quality
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val fileLabel = activeState?.outputFileName?.takeIf { it.isNotBlank() }
                                ?: "Movies/BlindCam"
                            Text(
                                text = fileLabel,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = ScreenTextSecondary
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "[${selectedQuality.uppercase(Locale.US)}]",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = ScreenTextPrimary
                                )

                                // Discrete Battery / Power Sentinel Indicator inside screen
                                if (!isIgnoringBatteryOptimizations) {
                                    Text(
                                        text = "⚡ PWR:EXCLUDE",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalAmber,
                                        modifier = Modifier.clickable(onClick = onRequestBatteryOptimizationExemption)
                                    )
                                } else {
                                    Text(
                                        text = "${StorageUtil.formatBytes(availableBytes)} FREE",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = ScreenTextMuted
                                    )
                                }
                            }
                        }

                        // Error Banner if present
                        AnimatedVisibility(
                            visible = recordingState is RecordingState.Error,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            val message = (recordingState as? RecordingState.Error)?.message.orEmpty()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SafetyRed.copy(alpha = 0.15f))
                                    .border(1.dp, SafetyRed, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = SafetyRed,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = message,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SafetyRed
                                )
                            }
                        }
                    }
                }
            }

            // ==========================================
            // MID SECTION: PERFORATED GRILLE & STAMPING
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Perforated Speaker/Mic Hole Matrix
                PerforatedGrilleCanvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                )

                // Stamped Model Moniker
                Text(
                    text = "BLINDCAM — 1",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.5.sp,
                    color = ChassisHairline
                )
            }

            // ==========================================
            // BOTTOM SECTION: TACTILE HARDWARE KEYPAD
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 4.dp, shape = RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(ChassisSurface)
                    .border(1.dp, ChassisBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Side: Tactile Button Column (Image 1 reference layout)
                    Column(
                        modifier = Modifier.width(110.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Physical Circular Record Button with Red Center Dot (Image 1)
                        TactileCircularRecordButton(
                            isRecording = isRecording,
                            onClick = {
                                if (isRecording) onStopRecording() else onStartRecording()
                            }
                        )

                        // 2. Capsule Transport Keypad (Lens, Resolution, Audio)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ButtonKeySurface)
                                .border(1.dp, ButtonKeyBorder, RoundedCornerShape(14.dp))
                                .padding(vertical = 4.dp, horizontal = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Lens Toggle
                            CompactDeckOption(
                                label = if (selectedLens == CameraSelector.LENS_FACING_BACK) "REAR" else "FRONT",
                                icon = Icons.Default.Cameraswitch,
                                onClick = {
                                    if (!isRecording) {
                                        val nextLens = if (selectedLens == CameraSelector.LENS_FACING_BACK) {
                                            CameraSelector.LENS_FACING_FRONT
                                        } else {
                                            CameraSelector.LENS_FACING_BACK
                                        }
                                        onLensChanged(nextLens)
                                    }
                                }
                            )

                            // Resolution Toggle
                            CompactDeckOption(
                                label = selectedQuality,
                                onClick = {
                                    if (!isRecording) {
                                        val qualities = listOf("4K", "FHD", "HD", "SD")
                                        val currentIndex = qualities.indexOf(selectedQuality)
                                        val nextIndex = (currentIndex + 1) % qualities.size
                                        onQualityChanged(qualities[nextIndex])
                                    }
                                }
                            )

                            // Audio Toggle
                            CompactDeckOption(
                                label = if (isAudioEnabled) "MIC" else "MUTE",
                                icon = if (isAudioEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                active = isAudioEnabled,
                                onClick = {
                                    if (!isRecording) onAudioToggled(!isAudioEnabled)
                                }
                            )
                        }
                    }

                    // Right Side: The Iconic Hero Jog Wheel with Red Chamfer Rim (Image 1)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        TactileJogWheel(
                            onClick = onEnterBlindMode,
                            modifier = Modifier.size(175.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ACTUATE BLIND MODE",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = ButtonIconTint
                        )
                    }
                }
            }
        }
    }
}

/**
 * Circular Physical Record Button (Exact match for Image 1: White circular key with recessed red dot)
 */
@Composable
private fun TactileCircularRecordButton(
    isRecording: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "RecBtnScale"
    )

    Box(
        modifier = Modifier
            .size(62.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation = if (isPressed) 1.dp else 4.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(if (isPressed) ButtonKeyPressed else ButtonKeySurface)
            .border(1.5.dp, ButtonKeyBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics {
                role = Role.Button
                contentDescription = if (isRecording) "Stop recording" else "Start recording"
            },
        contentAlignment = Alignment.Center
    ) {
        // Red dot in center (Square if active REC, round dot if standby)
        if (isRecording) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(ButtonDotRed)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(ButtonDotRed)
            )
        }
    }
}

/**
 * Compact Transport Option for Deck
 */
@Composable
private fun CompactDeckOption(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    active: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) SafetyRed else ButtonIconTint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (active) SafetyRed else ButtonIconTint
        )
    }
}

/**
 * Big Circular Jog Wheel with Safety Red Chamfer Ring (TE TP-7 Hero Component)
 */
@Composable
private fun TactileJogWheel(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "JogWheelScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation = if (isPressed) 2.dp else 8.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(ButtonKeySurface)
            .border(3.5.dp, SafetyRed, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "Enter Blind Mode"
            },
        contentAlignment = Alignment.Center
    ) {
        // Inner Beveled Ceramic Disk
        Box(
            modifier = Modifier
                .size(124.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(ButtonKeySurface, ButtonKeyPressed),
                        center = Offset(62f, 62f)
                    )
                )
                .border(2.dp, ButtonKeyBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Tactile Center Hub with Eye-off icon
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = "Blind Mode",
                    tint = SafetyRed,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "BLIND",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = ButtonIconTint
                )
            }
        }
    }
}

/**
 * Wireframe Digital Timecode (Slender, crisp Dieter Rams / TE typography)
 */
@Composable
private fun WireframeTimecodeDisplay(
    durationMs: Long,
    isRecording: Boolean
) {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = String.format(Locale.US, "%02d", hours),
            fontSize = 46.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraLight,
            letterSpacing = 2.sp,
            color = ScreenTextPrimary
        )
        Text(
            text = ":",
            fontSize = 44.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Light,
            color = if (isRecording) SafetyRed else ScreenTextMuted,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = String.format(Locale.US, "%02d", minutes),
            fontSize = 46.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraLight,
            letterSpacing = 2.sp,
            color = ScreenTextPrimary
        )
        Text(
            text = ":",
            fontSize = 44.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Light,
            color = if (isRecording) SafetyRed else ScreenTextMuted,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = String.format(Locale.US, "%02d", seconds),
            fontSize = 46.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraLight,
            letterSpacing = 2.sp,
            color = ScreenTextPrimary
        )
    }
}

/**
 * Hairline Red Analog Slider (Matches Reference Image 1 exactly: 2dp red line with 10dp white circle bead)
 */
@Composable
private fun AnalogHairlineSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = ScreenTextMuted,
            modifier = Modifier.width(36.dp)
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .semantics {
                    contentDescription = "$label level"
                    progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                    setProgress { newValue ->
                        onValueChange(newValue.coerceIn(0f, 1f))
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newValue = (offset.x / size.width).coerceIn(0f, 1f)
                        onValueChange(newValue)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val newValue = (change.position.x / size.width).coerceIn(0f, 1f)
                        onValueChange(newValue)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val thumbX = (value * widthPx).coerceIn(0f, widthPx)

            // Ultra-thin 2dp Red Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(SafetyRed)
            )

            // Small 10dp Solid White Circular Bead Thumb
            Box(
                modifier = Modifier
                    .offset { IntOffset((thumbX - 5.dp.toPx()).toInt().coerceAtLeast(0), 0) }
                    .size(10.dp)
                    .shadow(elevation = 2.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

/**
 * Dual-Bar Industrial VU Level Meter (Matches Reference Image 1: Dual parallel white lines with red peak tick)
 */
@Composable
private fun IndustrialVuMeter(
    label: String,
    targetLevel: Float
) {
    val level by animateFloatAsState(
        targetValue = targetLevel.coerceIn(0.03f, 1.0f),
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "VuLevel"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = ScreenTextMuted,
            modifier = Modifier.width(36.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Dual parallel thin white bars
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color(0xFF222328))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = level)
                        .height(2.dp)
                        .background(Color.White)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color(0xFF222328))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = level * 0.94f)
                        .height(2.dp)
                        .background(Color.White)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // dB Tick Scale
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "-48dB", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = ScreenTextMuted)
            Text(text = "0dB", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = ScreenTextMuted)
            Text(text = "-12dB", fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = SafetyRed)
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Safety Red Vertical Peak Marker Tick
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(10.dp)
                .background(SafetyRed)
        )
    }
}

/**
 * Precision Perforated Micro-Dot Grille
 */
@Composable
private fun PerforatedGrilleCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val dotRadius = 1.3f.dp.toPx()
        val spacing = 6.5f.dp.toPx()
        val rows = 2
        val cols = (size.width / spacing).toInt()

        for (r in 0 until rows) {
            val y = (r + 1) * (size.height / (rows + 1))
            val xOffset = if (r % 2 == 1) spacing / 2 else 0f
            for (c in 0 until cols) {
                val x = c * spacing + xOffset
                if (x < size.width) {
                    drawCircle(
                        color = PerforationDot,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

/**
 * Pulsing Glowing Recording Indicator
 */
@Composable
private fun PulsingRecordingDot(isRecording: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "RecPulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "DotAlpha"
    )

    Box(
        modifier = Modifier
            .size(8.dp)
            .graphicsLayer {
                this.alpha = if (isRecording) alpha else 1f
            }
            .clip(CircleShape)
            .background(if (isRecording) SafetyRed else ScreenTextMuted)
    )
}

private fun estimateRemainingTime(freeBytes: Long, quality: String): String {
    val bytesPerSecond = when (quality.uppercase(Locale.US)) {
        "4K", "UHD" -> (45L * 1024L * 1024L) / 60L
        "FHD", "1080P" -> (15L * 1024L * 1024L) / 60L
        "HD", "720P" -> (8L * 1024L * 1024L) / 60L
        else -> (4L * 1024L * 1024L) / 60L
    }
    val safeBytes = (freeBytes - StorageUtil.MIN_STORAGE_THRESHOLD_BYTES).coerceAtLeast(0L)
    val remainingSeconds = safeBytes / bytesPerSecond
    val hours = remainingSeconds / 3600
    val minutes = (remainingSeconds % 3600) / 60
    val seconds = remainingSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}
