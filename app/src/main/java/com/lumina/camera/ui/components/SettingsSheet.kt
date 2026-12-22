package com.lumina.camera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.camera.data.CameraPrefsState
import com.lumina.camera.model.AppLanguage
import com.lumina.camera.model.DeviceCameraInfo
import com.lumina.camera.model.VideoQualityOption
import com.lumina.camera.ui.strings.Strings
import com.lumina.camera.ui.theme.LuminaGold
import com.lumina.camera.ui.theme.LuminaSurface
import com.lumina.camera.ui.theme.LuminaSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    prefs: CameraPrefsState,
    deviceInfo: DeviceCameraInfo,
    strings: Strings,
    onUpdate: (CameraPrefsState) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LuminaSurface,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.settingsTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Group 1: Image quality & Live Photo
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LuminaSurfaceElevated)
            ) {
                SettingToggleRow(
                    title = strings.smartHdrEnhance,
                    subtitle = strings.smartHdrDesc,
                    checked = prefs.smartHdrEnabled
                ) { onUpdate(prefs.copy(smartHdrEnabled = it)) }
                SheetDivider()
                SettingToggleRow(
                    title = strings.saveLiveMotionAudio,
                    checked = prefs.liveAudioEnabled
                ) { onUpdate(prefs.copy(liveAudioEnabled = it)) }
                SheetDivider()
                SettingChoiceRow(
                    title = strings.liveDurationLabel,
                    options = listOf(1500L to "1.5s", 2200L to "2.2s", 3000L to "3.0s"),
                    selected = prefs.liveDurationMs
                ) { onUpdate(prefs.copy(liveDurationMs = it)) }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Group 2: Composition & UX
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LuminaSurfaceElevated)
            ) {
                SettingToggleRow(title = strings.gridOverlay, checked = prefs.gridEnabled) {
                    onUpdate(prefs.copy(gridEnabled = it))
                }
                SheetDivider()
                SettingToggleRow(title = strings.horizonLevel, checked = prefs.levelEnabled) {
                    onUpdate(prefs.copy(levelEnabled = it))
                }
                SheetDivider()
                SettingToggleRow(title = strings.mirrorFront, checked = prefs.mirrorFront) {
                    onUpdate(prefs.copy(mirrorFront = it))
                }
                SheetDivider()
                SettingToggleRow(title = strings.hapticsEnabled, checked = prefs.hapticsEnabled) {
                    onUpdate(prefs.copy(hapticsEnabled = it))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Group 3: Video & Language
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LuminaSurfaceElevated)
            ) {
                val qualityOptions = buildList {
                    add(VideoQualityOption.HD_1080P to "1080p")
                    if (deviceInfo.supports4kVideo) add(VideoQualityOption.UHD_4K to "4K")
                }
                SettingChoiceRow(
                    title = strings.videoQuality,
                    options = qualityOptions,
                    selected = prefs.videoQuality
                ) { onUpdate(prefs.copy(videoQuality = it)) }
                SheetDivider()
                SettingToggleRow(title = strings.videoStabilization, checked = prefs.videoStabilization) {
                    onUpdate(prefs.copy(videoStabilization = it))
                }
                SheetDivider()
                SettingChoiceRow(
                    title = strings.language,
                    options = listOf(AppLanguage.AR to "العربية", AppLanguage.EN to "EN"),
                    selected = prefs.language
                ) { onUpdate(prefs.copy(language = it)) }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Hardware capabilities badge footer
            Text(
                text = buildString {
                    append("Lumina Camera 1.0  •  ")
                    if (deviceInfo.supportsHdrExtension) append("HW HDR ")
                    if (deviceInfo.supportsBokehExtension) append("HW Bokeh ")
                    if (deviceInfo.supportsNightExtension) append("HW Night ")
                    if (deviceInfo.hasUltrawide) append("Ultrawide ")
                    if (deviceInfo.supports4kVideo) append("4K ")
                },
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = LuminaGold,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.White.copy(alpha = 0.18f)
            )
        )
    }
}

@Composable
private fun <T> SettingChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, label) ->
                val active = value == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) LuminaGold else Color.White.copy(alpha = 0.1f))
                        .clickable { onSelect(value) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.08f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
