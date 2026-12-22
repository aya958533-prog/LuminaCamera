package com.lumina.camera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.camera.model.AppLanguage
import com.lumina.camera.model.PhotographicStyle
import com.lumina.camera.ui.strings.Strings
import com.lumina.camera.ui.theme.LuminaGlassBorder
import com.lumina.camera.ui.theme.LuminaGold

@Composable
fun StylesDrawer(
    currentStyle: PhotographicStyle,
    toneAdjust: Float,
    warmthAdjust: Float,
    strings: Strings,
    onSelectStyle: (PhotographicStyle) -> Unit,
    onToneChange: (Float) -> Unit,
    onWarmthChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAr = strings.lang == AppLanguage.AR

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xD9111113))
            .border(0.6.dp, LuminaGlassBorder, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = strings.stylesTitle,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = strings.reset,
                color = LuminaGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isAr) currentStyle.descriptionAr else currentStyle.descriptionEn,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            PhotographicStyle.entries.forEach { style ->
                val selected = style == currentStyle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelectStyle(style) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(styleSwatchBrush(style))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) LuminaGold else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = if (isAr) style.labelAr else style.labelEn,
                        color = if (selected) LuminaGold else Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tone slider
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = strings.tone,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                modifier = Modifier.weight(0.32f)
            )
            Slider(
                value = toneAdjust,
                onValueChange = onToneChange,
                valueRange = -1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = LuminaGold,
                    activeTrackColor = LuminaGold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.weight(0.56f)
            )
            Text(
                text = String.format(java.util.Locale.US, "%+.0f", toneAdjust * 50),
                color = LuminaGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(0.12f)
            )
        }

        // Warmth slider
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = strings.warmth,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                modifier = Modifier.weight(0.32f)
            )
            Slider(
                value = warmthAdjust,
                onValueChange = onWarmthChange,
                valueRange = -1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = LuminaGold,
                    activeTrackColor = LuminaGold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier.weight(0.56f)
            )
            Text(
                text = String.format(java.util.Locale.US, "%+.0f", warmthAdjust * 50),
                color = LuminaGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(0.12f)
            )
        }
    }
}

private fun styleSwatchBrush(style: PhotographicStyle): Brush = when (style) {
    PhotographicStyle.NATURAL -> Brush.linearGradient(listOf(Color(0xFFE8C8A0), Color(0xFF7B9EB8), Color(0xFF3A4A52)))
    PhotographicStyle.RICH_CONTRAST -> Brush.linearGradient(listOf(Color(0xFFD99A6C), Color(0xFF28415C), Color(0xFF101318)))
    PhotographicStyle.VIBRANT -> Brush.linearGradient(listOf(Color(0xFFFFB74D), Color(0xFF42A5F5), Color(0xFF26A69A)))
    PhotographicStyle.WARM_GOLD -> Brush.linearGradient(listOf(Color(0xFFFFD54F), Color(0xFFE68A47), Color(0xFF5D3A21)))
    PhotographicStyle.COOL_EDITORIAL -> Brush.linearGradient(listOf(Color(0xFFCFD8DC), Color(0xFF546E7A), Color(0xFF1E2D38)))
    PhotographicStyle.SILVERTONE -> Brush.linearGradient(listOf(Color(0xFFF5F5F5), Color(0xFF757575), Color(0xFF121212)))
    PhotographicStyle.ORIGINAL -> Brush.linearGradient(listOf(Color(0xFF9E9E9E), Color(0xFF616161), Color(0xFF303030)))
}
