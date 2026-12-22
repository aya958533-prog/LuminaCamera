package com.lumina.camera.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.camera.model.CaptureMode
import com.lumina.camera.ui.strings.Strings
import com.lumina.camera.ui.theme.LuminaGlass
import com.lumina.camera.ui.theme.LuminaGlassBorder
import com.lumina.camera.ui.theme.LuminaGold
import com.lumina.camera.ui.theme.LuminaRed
import kotlin.math.abs

/**
 * Authentic iPhone Live Photo concentric rings icon.
 */
@Composable
fun LivePhotoIcon(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 24.dp,
    tint: Color = if (enabled) LuminaGold else Color.White.copy(alpha = 0.8f)
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val stroke = 1.5.dp.toPx()

        // Outer dashed ring
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.44f,
            center = c,
            style = Stroke(
                width = stroke,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
            )
        )
        // Middle solid ring
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.27f,
            center = c,
            style = Stroke(width = stroke)
        )
        // Inner dot
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.11f,
            center = c
        )
        // Diagonal strike-through when OFF
        if (!enabled) {
            drawLine(
                color = tint,
                start = Offset(size.width * 0.16f, size.height * 0.84f),
                end = Offset(size.width * 0.84f, size.height * 0.16f),
                strokeWidth = 1.6.dp.toPx()
            )
        }
    }
}

/**
 * Signature iPhone shutter button with Live Photo capture halo and smooth Video record morph.
 */
@Composable
fun ShutterButton(
    mode: CaptureMode,
    isRecording: Boolean,
    isBusy: Boolean,
    isCapturingLive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVideo = mode == CaptureMode.VIDEO
    val innerColor by animateColorAsState(
        targetValue = when {
            isVideo -> LuminaRed
            isCapturingLive -> LuminaGold
            else -> Color.White
        },
        animationSpec = tween(180),
        label = "shutter_color"
    )
    val innerSize by animateDpAsState(
        targetValue = when {
            isRecording -> 30.dp
            isBusy && !isCapturingLive -> 52.dp
            else -> 60.dp
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 450f),
        label = "shutter_size"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 8.dp else 32.dp,
        animationSpec = tween(200),
        label = "shutter_corner"
    )

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "pulse_scale"
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (isBusy && !isCapturingLive) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "btn_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(80.dp)
            .scale(if (isCapturingLive) pulseScale else buttonScale)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        // Outer ring
        Box(
            modifier = Modifier
                .size(76.dp)
                .border(
                    width = 4.dp,
                    color = if (isCapturingLive) LuminaGold else Color.White,
                    shape = CircleShape
                )
        )
        // Inner shutter circle / recording stop square
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(innerColor)
        )
    }
}

/**
 * iPhone-style zoom stop pill (`0.5`, `1x`, `2`, `3`, `5`).
 */
@Composable
fun ZoomSelectorPill(
    zoomStops: List<Float>,
    currentZoom: Float,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(LuminaGlass)
            .border(0.6.dp, LuminaGlassBorder, RoundedCornerShape(50))
            .padding(horizontal = 5.dp, vertical = 4.dp)
    ) {
        zoomStops.forEach { stop ->
            val nearest = zoomStops.minByOrNull { abs(it - currentZoom) } ?: 1f
            val selected = abs(stop - nearest) < 0.01f
            val label = if (selected) {
                if (abs(currentZoom - 1f) < 0.08f) "1×"
                else if (currentZoom < 1f) String.format(java.util.Locale.US, ".%.0f×", currentZoom * 10f)
                else if (abs(currentZoom - currentZoom.toInt()) < 0.08f) "${currentZoom.toInt()}×"
                else String.format(java.util.Locale.US, "%.1f×", currentZoom)
            } else {
                if (stop < 1f) String.format(java.util.Locale.US, ".%.0f", stop * 10f)
                else "${stop.toInt()}"
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (selected) 36.dp else 30.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.Black.copy(alpha = 0.58f) else Color.Transparent)
                    .clickable { onSelectZoom(stop) }
            ) {
                Text(
                    text = label,
                    color = if (selected) LuminaGold else Color.White.copy(alpha = 0.9f),
                    fontSize = if (selected) 11.sp else 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Clean iOS-style bottom camera mode strip.
 */
@Composable
fun ModeSwitcherBar(
    currentMode: CaptureMode,
    strings: Strings,
    onSelectMode: (CaptureMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = listOf(
        CaptureMode.VIDEO,
        CaptureMode.PHOTO,
        CaptureMode.PORTRAIT,
        CaptureMode.NIGHT,
        CaptureMode.PRO
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .height(34.dp)
            .padding(horizontal = 24.dp)
    ) {
        modes.forEach { mode ->
            val active = mode == currentMode
            Text(
                text = strings.modeLabel(mode),
                color = if (active) LuminaGold else Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectMode(mode) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}
