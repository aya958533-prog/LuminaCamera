package com.lumina.camera.ui.screens

import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.camera.core.CameraSelector
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.extensions.ExtensionMode
import com.lumina.camera.camera.CameraEngine
import com.lumina.camera.camera.OrientationSensor
import com.lumina.camera.data.CameraPrefsState
import com.lumina.camera.data.MediaRepository
import com.lumina.camera.imaging.ColorPipeline
import com.lumina.camera.model.AspectRatioMode
import com.lumina.camera.model.CaptureMode
import com.lumina.camera.model.DeviceCameraInfo
import com.lumina.camera.model.FlashMode
import com.lumina.camera.model.PhotographicStyle
import com.lumina.camera.model.ProSettings
import com.lumina.camera.model.TimerMode
import com.lumina.camera.ui.components.CompositionGridOverlay
import com.lumina.camera.ui.components.FocusReticleOverlay
import com.lumina.camera.ui.components.HorizonLevelOverlay
import com.lumina.camera.ui.components.LivePhotoIcon
import com.lumina.camera.ui.components.ModeSwitcherBar
import com.lumina.camera.ui.components.ProControlsBar
import com.lumina.camera.ui.components.SettingsBottomSheet
import com.lumina.camera.ui.components.ShutterButton
import com.lumina.camera.ui.components.StylesDrawer
import com.lumina.camera.ui.components.ZoomSelectorPill
import com.lumina.camera.ui.strings.Strings
import com.lumina.camera.ui.theme.LuminaGlass
import com.lumina.camera.ui.theme.LuminaGlassBorder
import com.lumina.camera.ui.theme.LuminaGold
import com.lumina.camera.ui.theme.LuminaRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun CameraScreen(
    prefs: CameraPrefsState,
    strings: Strings,
    hasAudioPermission: Boolean,
    mediaRepository: MediaRepository,
    lastThumbnail: Bitmap?,
    onUpdatePrefs: (CameraPrefsState) -> Unit,
    onMediaSaved: () -> Unit,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val cameraEngine = remember { CameraEngine(context) }
    val orientationSensor = remember { OrientationSensor(context) }

    var engineReady by remember { mutableStateOf(false) }
    var deviceInfo by remember { mutableStateOf(DeviceCameraInfo()) }
    var currentMode by remember { mutableStateOf(CaptureMode.PHOTO) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableStateOf(FlashMode.AUTO) }
    var timerMode by remember { mutableStateOf(TimerMode.OFF) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    var proSettings by remember { mutableStateOf(ProSettings()) }

    var showStylesDrawer by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    var isBusy by remember { mutableStateOf(false) }
    var isCapturingLive by remember { mutableStateOf(false) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var isVideoPaused by remember { mutableStateOf(false) }
    var videoDurationMs by remember { mutableLongStateOf(0L) }
    var activeVideoFile by remember { mutableStateOf<File?>(null) }

    var countdownSec by remember { mutableIntStateOf(0) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var flipRotation by remember { mutableFloatStateOf(0f) }

    // Focus reticle state
    var focusPos by remember { mutableStateOf<Offset?>(null) }
    var focusLocked by remember { mutableStateOf(false) }
    var evNormalized by remember { mutableFloatStateOf(0f) }
    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }

    // Horizon level sensor state
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var isLevel by remember { mutableStateOf(false) }
    var isFlat by remember { mutableStateOf(false) }

    // Shutter blink flash animation
    val shutterFlashAlpha = remember { Animatable(0f) }
    val animatedFlip by animateFloatAsState(
        targetValue = flipRotation,
        animationSpec = tween(320),
        label = "flip_anim"
    )

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    fun showToast(msg: String) {
        toastMessage = msg
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000L)
            toastMessage = null
        }
    }

    fun haptic(strong: Boolean = false) {
        if (!prefs.hapticsEnabled) return
        view.performHapticFeedback(
            if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CLOCK_TICK
        )
    }

    // Initialize CameraEngine & OrientationSensor
    LaunchedEffect(Unit) {
        engineReady = cameraEngine.initialize()
    }

    DisposableEffect(Unit) {
        orientationSensor.start { deg, level, flat ->
            rollDeg = deg
            isLevel = level
            isFlat = flat
        }
        onDispose {
            orientationSensor.stop()
            cameraEngine.release()
        }
    }

    // Rebind camera whenever core binding config changes
    LaunchedEffect(
        engineReady,
        currentMode,
        lensFacing,
        prefs.aspectRatio,
        prefs.livePhotoEnabled,
        prefs.smartHdrEnabled,
        prefs.videoQuality,
        prefs.videoStabilization
    ) {
        if (!engineReady) return@LaunchedEffect
        cameraEngine.bind(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            mode = currentMode,
            lensFacing = lensFacing,
            aspectRatio = prefs.aspectRatio,
            flashMode = flashMode,
            livePhotoEnabled = prefs.livePhotoEnabled,
            smartHdrEnabled = prefs.smartHdrEnabled,
            videoQuality = prefs.videoQuality,
            videoStabilization = prefs.videoStabilization,
            onReady = { info ->
                deviceInfo = info
                if (currentMode == CaptureMode.PRO) {
                    cameraEngine.applyProSettings(proSettings)
                } else {
                    cameraEngine.resetAutoControls()
                }
            },
            onZoomChanged = { currentZoom = it },
            onError = { err -> showToast("${strings.cameraError}: $err") }
        )
    }

    // Apply live ColorMatrix preview filter on Android 12+ (API 31+)
    LaunchedEffect(prefs.style, prefs.toneAdjust, prefs.warmthAdjust, currentMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val matrix = ColorPipeline.buildColorMatrix(
                style = prefs.style,
                toneAdjust = prefs.toneAdjust,
                warmthAdjust = prefs.warmthAdjust,
                nightBoost = (currentMode == CaptureMode.NIGHT)
            )
            if (prefs.style == PhotographicStyle.ORIGINAL &&
                prefs.toneAdjust == 0f &&
                prefs.warmthAdjust == 0f &&
                currentMode != CaptureMode.NIGHT
            ) {
                previewView.setRenderEffect(null)
            } else {
                previewView.setRenderEffect(
                    RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
                )
            }
        }
    }

    // Auto-hide focus reticle after 3.5s unless locked
    LaunchedEffect(focusPos, focusLocked) {
        if (focusPos != null && !focusLocked) {
            delay(3500L)
            focusPos = null
        }
    }

    // Apply Pro settings whenever changed in Pro mode
    LaunchedEffect(proSettings, currentMode) {
        if (engineReady && currentMode == CaptureMode.PRO) {
            cameraEngine.applyProSettings(proSettings)
        }
    }

    fun triggerShutterBlink() {
        scope.launch {
            shutterFlashAlpha.snapTo(0.85f)
            shutterFlashAlpha.animateTo(0f, tween(220))
        }
    }

    fun performStillOrLiveCapture() {
        if (isBusy) return
        scope.launch {
            // Optional timer countdown
            if (timerMode.seconds > 0) {
                for (sec in timerMode.seconds downTo 1) {
                    countdownSec = sec
                    haptic(false)
                    delay(1000L)
                }
                countdownSec = 0
            }

            isBusy = true
            haptic(true)
            triggerShutterBlink()

            val tempJpg = File(context.cacheDir, "lumina_still_${System.currentTimeMillis()}.jpg")
            val tempMp4 = File(context.cacheDir, "lumina_live_${System.currentTimeMillis()}.mp4")
            val wantLive = currentMode == CaptureMode.PHOTO && prefs.livePhotoEnabled &&
                !cameraEngine.isVendorExtensionActive(ExtensionMode.HDR)

            val (stillOk, clipOk) = if (wantLive) {
                isCapturingLive = true
                showToast(strings.liveCapturing)
                val res = cameraEngine.recordLiveMotionClip(
                    outputFile = tempMp4,
                    durationMs = prefs.liveDurationMs,
                    withAudio = prefs.liveAudioEnabled && hasAudioPermission
                ) {
                    cameraEngine.captureStillPhoto(tempJpg)
                }
                isCapturingLive = false
                res
            } else {
                cameraEngine.captureStillPhoto(tempJpg) to false
            }

            if (stillOk && tempJpg.exists()) {
                val processedBytes = withContext(Dispatchers.Default) {
                    val useSoftBokeh = currentMode == CaptureMode.PORTRAIT &&
                        !cameraEngine.isVendorExtensionActive(ExtensionMode.BOKEH)
                    val useNightBoost = currentMode == CaptureMode.NIGHT &&
                        !cameraEngine.isVendorExtensionActive(ExtensionMode.NIGHT)
                    ColorPipeline.processCapturedFile(
                        sourceFile = tempJpg,
                        style = prefs.style,
                        toneAdjust = prefs.toneAdjust,
                        warmthAdjust = prefs.warmthAdjust,
                        smartHdr = prefs.smartHdrEnabled,
                        aspectRatio = prefs.aspectRatio,
                        mirrorHorizontal = (lensFacing == CameraSelector.LENS_FACING_FRONT && prefs.mirrorFront),
                        applySoftPortraitBokeh = useSoftBokeh,
                        applyNightBoost = useNightBoost
                    )
                }

                val savedUri = mediaRepository.savePhoto(
                    jpegBytes = processedBytes,
                    isLivePhoto = clipOk,
                    liveVideoSource = if (clipOk) tempMp4 else null
                )
                if (savedUri != null) {
                    showToast(if (clipOk) strings.liveSaved else strings.photoSaved)
                    onMediaSaved()
                }
            } else {
                showToast(strings.cameraError)
            }

            tempJpg.delete()
            tempMp4.delete()
            isBusy = false
        }
    }

    fun toggleVideoRecording() {
        if (isRecordingVideo) {
            haptic(true)
            cameraEngine.stopVideoRecording()
            return
        }
        val outFile = File(context.cacheDir, "lumina_vid_${System.currentTimeMillis()}.mp4")
        activeVideoFile = outFile
        videoDurationMs = 0L
        isVideoPaused = false
        haptic(true)

        cameraEngine.startVideoRecording(
            outputFile = outFile,
            withAudio = hasAudioPermission,
            onStarted = { isRecordingVideo = true },
            onDurationTick = { videoDurationMs = it },
            onFinished = { ok ->
                isRecordingVideo = false
                isVideoPaused = false
                videoDurationMs = 0L
                val file = activeVideoFile
                activeVideoFile = null
                if (ok && file != null) {
                    scope.launch {
                        val saved = mediaRepository.saveVideo(file)
                        file.delete()
                        if (saved != null) {
                            showToast(strings.videoSaved)
                            onMediaSaved()
                        }
                    }
                } else {
                    file?.delete()
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ─── Top iPhone-style Frosted Control Bar ───
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 14.dp)
        ) {
            // Flash cycle button
            IconButton(
                onClick = {
                    if (!deviceInfo.hasFlash) return@IconButton
                    flashMode = when (flashMode) {
                        FlashMode.AUTO -> FlashMode.ON
                        FlashMode.ON -> FlashMode.OFF
                        FlashMode.OFF -> if (currentMode == CaptureMode.VIDEO) FlashMode.TORCH else FlashMode.AUTO
                        FlashMode.TORCH -> FlashMode.AUTO
                    }
                    cameraEngine.setFlashMode(flashMode)
                    haptic(false)
                }
            ) {
                Icon(
                    imageVector = when (flashMode) {
                        FlashMode.AUTO -> Icons.Rounded.FlashAuto
                        FlashMode.ON -> Icons.Rounded.FlashOn
                        FlashMode.OFF -> Icons.Rounded.FlashOff
                        FlashMode.TORCH -> Icons.Rounded.FlashlightOn
                    },
                    contentDescription = "Flash",
                    tint = if (flashMode == FlashMode.OFF) Color.White.copy(alpha = 0.7f) else LuminaGold,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Live Photo toggle (signature concentric rings!)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = currentMode == CaptureMode.PHOTO) {
                        val next = !prefs.livePhotoEnabled
                        onUpdatePrefs(prefs.copy(livePhotoEnabled = next))
                        showToast(if (next) strings.liveOn else strings.liveOff)
                        haptic(false)
                    }
                    .padding(8.dp)
                    .alpha(if (currentMode == CaptureMode.PHOTO) 1f else 0.3f)
            ) {
                LivePhotoIcon(enabled = prefs.livePhotoEnabled, sizeDp = 24.dp)
            }

            // Aspect ratio pill (`4:3` / `16:9` / `1:1`)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable {
                        val entries = AspectRatioMode.entries
                        val next = entries[(entries.indexOf(prefs.aspectRatio) + 1) % entries.size]
                        onUpdatePrefs(prefs.copy(aspectRatio = next))
                        haptic(false)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = prefs.aspectRatio.label,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Timer button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        val entries = TimerMode.entries
                        timerMode = entries[(entries.indexOf(timerMode) + 1) % entries.size]
                        haptic(false)
                    }
                    .padding(8.dp)
            ) {
                if (timerMode == TimerMode.OFF) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Timer",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = timerMode.label,
                        color = LuminaGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Photographic Styles button
            IconButton(
                onClick = {
                    showStylesDrawer = !showStylesDrawer
                    haptic(false)
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Styles",
                    tint = if (showStylesDrawer || prefs.style != PhotographicStyle.ORIGINAL) LuminaGold else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Settings button
            IconButton(
                onClick = {
                    showSettingsSheet = true
                    haptic(false)
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // ─── Rounded Viewfinder Canvas ───
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val targetAspect = if (currentMode == CaptureMode.VIDEO) AspectRatioMode.RATIO_16_9.ratio else prefs.aspectRatio.ratio

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(targetAspect, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF0A0A0C))
                    .onSizeChanged { viewfinderSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom != 1f) {
                                cameraEngine.setZoomRatio(currentZoom * zoom)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset ->
                                focusPos = offset
                                focusLocked = false
                                evNormalized = 0f
                                cameraEngine.tapToFocus(previewView, offset.x, offset.y, lockAeAf = false)
                                haptic(false)
                            },
                            onLongPress = { offset ->
                                focusPos = offset
                                focusLocked = true
                                cameraEngine.tapToFocus(previewView, offset.x, offset.y, lockAeAf = true)
                                showToast(strings.aeAfLocked)
                                haptic(true)
                            }
                        )
                    }
                    .pointerInput(focusPos) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (focusPos != null) {
                                val next = (evNormalized - dragAmount / 260f).coerceIn(-1f, 1f)
                                evNormalized = next
                                val range = deviceInfo.maxEv - deviceInfo.minEv
                                val idx = (deviceInfo.minEv + ((next + 1f) / 2f) * range).toInt()
                                cameraEngine.setExposureIndex(idx)
                            }
                        }
                    }
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Grid Overlay
                if (prefs.gridEnabled) {
                    CompositionGridOverlay()
                }

                // Horizon Leveler
                if (prefs.levelEnabled) {
                    HorizonLevelOverlay(rollDeg = rollDeg, isLevel = isLevel, isFlat = isFlat)
                }

                // Top status badges inside viewfinder
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                ) {
                    when {
                        isRecordingVideo -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(LuminaRed)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Text(
                                    text = formatDuration(videoDurationMs),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        isCapturingLive -> {
                            PillBadge(text = strings.liveBadge, bg = LuminaGold, fg = Color.Black)
                        }
                        currentMode == CaptureMode.PORTRAIT -> {
                            PillBadge(text = strings.portraitBadge, bg = LuminaGold.copy(alpha = 0.9f), fg = Color.Black)
                        }
                        currentMode == CaptureMode.NIGHT -> {
                            PillBadge(text = strings.nightBadge, bg = LuminaGold.copy(alpha = 0.9f), fg = Color.Black)
                        }
                        toastMessage != null -> {
                            PillBadge(text = toastMessage!!, bg = Color.Black.copy(alpha = 0.72f), fg = LuminaGold)
                        }
                        prefs.smartHdrEnabled && currentMode == CaptureMode.PHOTO -> {
                            PillBadge(text = strings.hdrActive, bg = Color.Black.copy(alpha = 0.45f), fg = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }

                // Focus Reticle + Exposure Sun Slider
                focusPos?.let { pos ->
                    FocusReticleOverlay(
                        position = pos,
                        evNormalized = evNormalized,
                        isLocked = focusLocked,
                        aeAfLockLabel = strings.aeAfLocked,
                        viewWidthPx = viewfinderSize.width.toFloat().coerceAtLeast(1f)
                    )
                }

                // Giant Timer Countdown Number
                if (countdownSec > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$countdownSec",
                            color = Color.White,
                            fontSize = 96.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Zoom selector pills anchored nicely inside bottom of viewfinder
                if (!showStylesDrawer && currentMode != CaptureMode.PRO) {
                    ZoomSelectorPill(
                        zoomStops = deviceInfo.zoomStops,
                        currentZoom = currentZoom,
                        onSelectZoom = { stop ->
                            cameraEngine.setZoomRatio(stop)
                            haptic(false)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                    )
                }

                // Shutter flash overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = shutterFlashAlpha.value))
                )
            }

            // Floating Styles Drawer
            androidx.compose.animation.AnimatedVisibility(
                visible = showStylesDrawer,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                StylesDrawer(
                    currentStyle = prefs.style,
                    toneAdjust = prefs.toneAdjust,
                    warmthAdjust = prefs.warmthAdjust,
                    strings = strings,
                    onSelectStyle = { onUpdatePrefs(prefs.copy(style = it)) },
                    onToneChange = { onUpdatePrefs(prefs.copy(toneAdjust = it)) },
                    onWarmthChange = { onUpdatePrefs(prefs.copy(warmthAdjust = it)) },
                    onReset = {
                        onUpdatePrefs(
                            prefs.copy(
                                style = PhotographicStyle.NATURAL,
                                toneAdjust = 0f,
                                warmthAdjust = 0f
                            )
                        )
                    }
                )
            }

            // Floating Pro Controls Bar
            androidx.compose.animation.AnimatedVisibility(
                visible = currentMode == CaptureMode.PRO && !showStylesDrawer,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                ProControlsBar(
                    settings = proSettings,
                    deviceInfo = deviceInfo,
                    strings = strings,
                    onChange = { proSettings = it }
                )
            }
        }

        // ─── Bottom Control Deck ───
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(top = 8.dp, bottom = 14.dp)
        ) {
            ModeSwitcherBar(
                currentMode = currentMode,
                strings = strings,
                onSelectMode = { mode ->
                    if (!isRecordingVideo) {
                        currentMode = mode
                        showStylesDrawer = false
                        haptic(false)
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                // Left button: Gallery Thumbnail (or Video Pause/Resume when recording!)
                if (isRecordingVideo) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                if (isVideoPaused) {
                                    cameraEngine.resumeVideoRecording()
                                    isVideoPaused = false
                                } else {
                                    cameraEngine.pauseVideoRecording()
                                    isVideoPaused = true
                                }
                                haptic(false)
                            }
                    ) {
                        Icon(
                            imageVector = if (isVideoPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Pause/Resume",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1A1A1E))
                            .border(1.dp, LuminaGlassBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenGallery)
                    ) {
                        if (lastThumbnail != null) {
                            Image(
                                bitmap = lastThumbnail.asImageBitmap(),
                                contentDescription = "Gallery",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = "Gallery",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Center: Signature Shutter Button
                ShutterButton(
                    mode = currentMode,
                    isRecording = isRecordingVideo,
                    isBusy = isBusy,
                    isCapturingLive = isCapturingLive,
                    onClick = {
                        if (currentMode == CaptureMode.VIDEO) toggleVideoRecording()
                        else performStillOrLiveCapture()
                    }
                )

                // Right button: Flip Camera (or Snapshot while recording!)
                if (isRecordingVideo) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                scope.launch {
                                    haptic(false)
                                    triggerShutterBlink()
                                    val temp = File(context.cacheDir, "lumina_snap_${System.currentTimeMillis()}.jpg")
                                    if (cameraEngine.captureStillPhoto(temp) && temp.exists()) {
                                        val bytes = withContext(Dispatchers.Default) {
                                            ColorPipeline.processCapturedFile(
                                                sourceFile = temp,
                                                style = prefs.style,
                                                toneAdjust = prefs.toneAdjust,
                                                warmthAdjust = prefs.warmthAdjust,
                                                smartHdr = prefs.smartHdrEnabled,
                                                aspectRatio = AspectRatioMode.RATIO_16_9,
                                                mirrorHorizontal = false,
                                                applySoftPortraitBokeh = false,
                                                applyNightBoost = false
                                            )
                                        }
                                        mediaRepository.savePhoto(bytes, false, null)
                                        onMediaSaved()
                                        showToast(strings.photoSaved)
                                    }
                                    temp.delete()
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(enabled = deviceInfo.hasFrontCamera && !isBusy) {
                                flipRotation += 180f
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                                haptic(false)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Flip Camera",
                            tint = Color.White,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer { rotationY = animatedFlip }
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            prefs = prefs,
            deviceInfo = deviceInfo,
            strings = strings,
            onUpdate = onUpdatePrefs,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun PillBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
