package com.lumina.camera.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.lumina.camera.ui.theme.LuminaGold
import kotlin.math.abs

/**
 * Rule-of-thirds grid overlay.
 */
@Composable
fun CompositionGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val color = Color.White.copy(alpha = 0.34f)
        val stroke = 0.7.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
        drawLine(color, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), stroke)
        drawLine(color, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
        drawLine(color, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), stroke)
    }
}

/**
 * iPhone iOS 17/18/26 style horizon spirit level that snaps golden yellow when perfectly horizontal.
 */
@Composable
fun HorizonLevelOverlay(
    rollDeg: Float,
    isLevel: Boolean,
    isFlat: Boolean,
    modifier: Modifier = Modifier
) {
    if (isFlat || abs(rollDeg) > 18f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = if (isLevel) 1.6.dp.toPx() else 1.2.dp.toPx()
        val wingLen = 28.dp.toPx()
        val centerGap = 36.dp.toPx()
        val activeColor = if (isLevel) LuminaGold else Color.White.copy(alpha = 0.65f)

        // Subtle fixed guide wings
        drawLine(
            color = Color.White.copy(alpha = if (isLevel) 0f else 0.35f),
            start = Offset(cx - centerGap - wingLen, cy),
            end = Offset(cx - centerGap, cy),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = if (isLevel) 0f else 0.35f),
            start = Offset(cx + centerGap, cy),
            end = Offset(cx + centerGap + wingLen, cy),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Rotating live horizon bar
        rotate(degrees = if (isLevel) 0f else -rollDeg, pivot = Offset(cx, cy)) {
            if (isLevel) {
                drawLine(
                    color = activeColor,
                    start = Offset(cx - centerGap - wingLen, cy),
                    end = Offset(cx + centerGap + wingLen, cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = activeColor,
                    start = Offset(cx - 28.dp.toPx(), cy),
                    end = Offset(cx + 28.dp.toPx(), cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
