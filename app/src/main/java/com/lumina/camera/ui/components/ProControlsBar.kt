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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.camera.model.DeviceCameraInfo
import com.lumina.camera.model.ProSettings
import com.lumina.camera.model.WhiteBalanceMode
import com.lumina.camera.ui.strings.Strings
import com.lumina.camera.ui.theme.LuminaGlassBorder
import com.lumina.camera.ui.theme.LuminaGold

private enum class ProTab { EV, ISO, SHUTTER, WB, FOCUS }

@Composable
fun ProControlsBar(
    settings: ProSettings,
    deviceInfo: DeviceCameraInfo,
    strings: Strings,
    onChange: (ProSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(ProTab.EV) }

    val isoOptions = listOf(null, 50, 100, 200, 400, 800, 1600, 3200)
        .filter { it == null || it in deviceInfo.minIso..deviceInfo.maxIso }
    val shutterOptions = listOf(
        null to "AUTO",
        (1_000_000_000L / 4000) to "1/4000",
        (1_000_000_000L / 1000) to "1/1000",
        (1_000_000_000L / 500) to "1/500",
        (1_000_000_000L / 250) to "1/250",
        (1_000_000_000L / 125) to "1/125",
        (1_000_000_000L / 60) to "1/60",
        (1_000_000_000L / 30) to "1/30",
        (1_000_000_000L / 15) to "1/15",
        (1_000_000_000L / 4) to "1/4",
        1_000_000_000L to "1s"
    ).filter { it.first == null || it.first!! in deviceInfo.minExposureNs..deviceInfo.maxExposureNs }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(0.6.dp, LuminaGlassBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // Tab strip with live readout
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            ProReadoutChip(
                label = "EV",
                value = String.format(java.util.Locale.US, "%+.1f", settings.evIndex * deviceInfo.evStep),
                selected = activeTab == ProTab.EV
            ) { activeTab = ProTab.EV }

            ProReadoutChip(
                label = "ISO",
                value = settings.iso?.toString() ?: "AUTO",
                selected = activeTab == ProTab.ISO
            ) { activeTab = ProTab.ISO }

            ProReadoutChip(
                label = "S",
                value = shutterOptions.firstOrNull { it.first == settings.shutterSpeedNs }?.second ?: "AUTO",
                selected = activeTab == ProTab.SHUTTER
            ) { activeTab = ProTab.SHUTTER }

            ProReadoutChip(
                label = "WB",
                value = if (strings.lang.code == "ar") settings.whiteBalance.labelAr else settings.whiteBalance.labelEn,
                selected = activeTab == ProTab.WB
            ) { activeTab = ProTab.WB }

            if (deviceInfo.supportsManualFocus) {
                ProReadoutChip(
                    label = "MF",
                    value = settings.focusDistanceNormalized?.let { "${(it * 100).toInt()}%" } ?: "AF",
                    selected = activeTab == ProTab.FOCUS
                ) { activeTab = ProTab.FOCUS }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (activeTab) {
            ProTab.EV -> {
                Slider(
                    value = settings.evIndex.toFloat(),
                    onValueChange = { onChange(settings.copy(evIndex = it.toInt())) },
                    valueRange = deviceInfo.minEv.toFloat()..deviceInfo.maxEv.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = LuminaGold,
                        activeTrackColor = LuminaGold,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            ProTab.ISO -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    isoOptions.forEach { iso ->
                        OptionChip(
                            label = iso?.toString() ?: "AUTO",
                            selected = settings.iso == iso
                        ) { onChange(settings.copy(iso = iso)) }
                    }
                }
            }
            ProTab.SHUTTER -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    shutterOptions.forEach { (ns, lbl) ->
                        OptionChip(
                            label = lbl,
                            selected = settings.shutterSpeedNs == ns
                        ) { onChange(settings.copy(shutterSpeedNs = ns)) }
                    }
                }
            }
            ProTab.WB -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WhiteBalanceMode.entries.forEach { wb ->
                        OptionChip(
                            label = if (strings.lang.code == "ar") wb.labelAr else wb.labelEn,
                            selected = settings.whiteBalance == wb
                        ) { onChange(settings.copy(whiteBalance = wb)) }
                    }
                }
            }
            ProTab.FOCUS -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OptionChip(
                        label = "AF",
                        selected = settings.focusDistanceNormalized == null
                    ) { onChange(settings.copy(focusDistanceNormalized = null)) }
                    Slider(
                        value = settings.focusDistanceNormalized ?: 0f,
                        onValueChange = { onChange(settings.copy(focusDistanceNormalized = it)) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = LuminaGold,
                            activeTrackColor = LuminaGold,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProReadoutChip(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) LuminaGold.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f))
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) LuminaGold else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = 9.sp, fontWeight = FontWeight.Medium)
        Text(value, color = if (selected) LuminaGold else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) LuminaGold else Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
