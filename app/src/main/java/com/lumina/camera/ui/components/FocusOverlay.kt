package com.lumina.camera.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.camera.ui.theme.LuminaGold
import kotlin.math.roundToInt

/**
 * Signature iPhone-style tap-to-focus yellow reticle with vertical sun exposure gauge.
 */
@Composable
fun FocusReticleOverlay(
    position: Offset,
    evNormalized: Float, // -1..+1
    isLocked: Boolean,
    aeAfLockLabel: String,
    viewWidthPx: Float,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "focus_scale"
    )
    val boxSizeDp = 76.dp
    val boxSizePx = with(density) { boxSizeDp.toPx() }
    val showSliderOnLeft = position.x > viewWidthPx * 0.72f

    Box(modifier = modifier.fillMaxSize()) {
        if (isLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .background(LuminaGold, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = aeAfLockLabel,
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.offset {
                val extraLeft = if (showSliderOnLeft) 38.dp.toPx() else 0f
                IntOffset(
                    x = (position.x - boxSizePx / 2f - extraLeft).roundToInt(),
                    y = (position.y - boxSizePx / 2f).roundToInt()
                )
            }
        ) {
            if (showSliderOnLeft) {
                ExposureSunBar(evNormalized = evNormalized)
                Spacer(modifier = Modifier.width(8.dp))
            }

            Canvas(modifier = Modifier.size(boxSizeDp)) {
                val s = size.width * scale
                val left = (size.width - s) / 2f
                val top = (size.height - s) / 2f
                val stroke = 1.4.dp.toPx()
                drawRect(
                    color = LuminaGold,
                    topLeft = Offset(left, top),
                    size = Size(s, s),
                    style = Stroke(width = stroke)
                )
                // iOS midpoint tick marks on all four edges
                val tick = 5.dp.toPx()
                val midX = size.width / 2f
                val midY = size.height / 2f
                drawLine(LuminaGold, Offset(midX, top), Offset(midX, top + tick), stroke)
                drawLine(LuminaGold, Offset(midX, top + s - tick), Offset(midX, top + s), stroke)
                drawLine(LuminaGold, Offset(left, midY), Offset(left + tick, midY), stroke)
                drawLine(LuminaGold, Offset(left + s - tick, midY), Offset(left + s, midY), stroke)
            }

            if (!showSliderOnLeft) {
                Spacer(modifier = Modifier.width(8.dp))
                ExposureSunBar(evNormalized = evNormalized)
            }
        }
    }
}

@Composable
private fun ExposureSunBar(evNormalized: Float) {
    val heightDp = 104.dp
    Box(
        modifier = Modifier
            .width(24.dp)
            .height(heightDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midX = size.width / 2f
            val lineW = 1.2.dp.toPx()
            val sunY = ((1f - evNormalized) / 2f).coerceIn(0f, 1f) * (size.height - 20.dp.toPx()) + 10.dp.toPx()
            val gap = 12.dp.toPx()
            if (sunY - gap > 0f) {
                drawLine(LuminaGold.copy(alpha = 0.72f), Offset(midX, 0f), Offset(midX, sunY - gap), lineW)
            }
            if (sunY + gap < size.height) {
                drawLine(LuminaGold.copy(alpha = 0.72f), Offset(midX, sunY + gap), Offset(midX, size.height), lineW)
            }
        }
        Icon(
            imageVector = Icons.Rounded.WbSunny,
            contentDescription = null,
            tint = LuminaGold,
            modifier = Modifier
                .size(18.dp)
                .offset(y = ((-evNormalized).coerceIn(-1f, 1f) * 40f).dp)
        )
    }
}
