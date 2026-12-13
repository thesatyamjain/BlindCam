package com.blindcam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.blindcam.ui.theme.AmoledBlack

/**
 * OLED Blackout Surface:
 * Completely zero-emission black screen simulating a powered-off device.
 * Consumes all gestures and intercepts touch to prevent system interactions.
 * Double-tap or long-press triggers the exit callback back to the dashboard.
 */
@Composable
fun BlindModeOverlay(
    onExitBlindMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .semantics {
                contentDescription = "Blind Mode active. Double tap or long press to exit."
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        onExitBlindMode()
                    },
                    onLongPress = {
                        onExitBlindMode()
                    }
                )
            }
    )
}
