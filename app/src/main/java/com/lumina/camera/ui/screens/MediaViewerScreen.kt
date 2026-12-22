package com.lumina.camera.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lumina.camera.data.MediaRepository
import com.lumina.camera.imaging.ColorPipeline
import com.lumina.camera.model.AppLanguage
import com.lumina.camera.model.CapturedMedia
import com.lumina.camera.model.MediaExifInfo
import com.lumina.camera.model.PhotographicStyle
import com.lumina.camera.ui.components.LivePhotoIcon
import com.lumina.camera.ui.strings.Strings
import com.lumina.camera.ui.theme.LuminaGlassBorder
import com.lumina.camera.ui.theme.LuminaGold
import com.lumina.camera.ui.theme.LuminaRed
import com.lumina.camera.ui.theme.LuminaSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

private enum class LiveSpeedMode(val labelEn: String, val labelAr: String, val speed: Float, val loop: Boolean) {
    NORMAL("LIVE", "لايف", 1.0f, false),
    LOOP("LOOP", "تكرار", 1.0f, true),
    SLOW("0.6×", "بطيء", 0.6f, true)
}

@Composable
fun MediaViewerScreen(
    media: CapturedMedia,
    mediaRepository: MediaRepository,
    strings: Strings,
    onDeleted: () -> Unit,
    onSavedCopy: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAr = strings.lang == AppLanguage.AR

    var bitmap by remember(media.uri) { mutableStateOf<Bitmap?>(null) }
    var liveClipFile by remember(media.uri) { mutableStateOf<File?>(null) }
    var isPlayingLive by remember { mutableStateOf(false) }
    var liveMode by remember { mutableStateOf(LiveSpeedMode.NORMAL) }
    var isPlayingVideo by remember(media.uri) { mutableStateOf(media.isVideo) }

    var showEditor by remember { mutableStateOf(false) }
    var selectedStyle by remember { mutableStateOf(PhotographicStyle.ORIGINAL) }
    var compareOriginal by remember { mutableStateOf(false) }
    var isSavingCopy by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    var showInfoDialog by remember { mutableStateOf(false) }
    var exifInfo by remember { mutableStateOf<MediaExifInfo?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val liveZoom by animateFloatAsState(
        targetValue = if (isPlayingLive) 1.045f else 1f,
        animationSpec = tween(300),
        label = "live_zoom"
    )

    LaunchedEffect(media.uri) {
        if (!media.isVideo) {
            bitmap = mediaRepository.loadFullBitmap(media.uri, maxDim = 2048)
            if (media.isLivePhoto) {
                liveClipFile = mediaRepository.resolveLiveVideoFile(media)
            }
        }
    }

    LaunchedEffect(showInfoDialog) {
        if (showInfoDialog && exifInfo == null) {
            exifInfo = mediaRepository.readExifInfo(media)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top header bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }

            if (media.isLivePhoto && !media.isVideo) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isPlayingLive) LuminaGold else Color.White.copy(alpha = 0.14f))
                        .clickable {
                            if (liveClipFile != null) {
                                isPlayingLive = !isPlayingLive
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    LivePhotoIcon(
                        enabled = true,
                        sizeDp = 16.dp,
                        tint = if (isPlayingLive) Color.Black else LuminaGold
                    )
                    Text(
                        text = if (isAr) liveMode.labelAr else liveMode.labelEn,
                        color = if (isPlayingLive) Color.Black else LuminaGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row {
                if (!media.isVideo) {
                    IconButton(onClick = { showEditor = !showEditor }) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Styles",
                            tint = if (showEditor) LuminaGold else Color.White
                        )
                    }
                }
                IconButton(onClick = { showInfoDialog = true }) {
                    Icon(Icons.Rounded.Info, contentDescription = "Info", tint = Color.White)
                }
            }
        }

        // Main viewer canvas
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(media.isLivePhoto, liveClipFile) {
                    if (media.isLivePhoto && !media.isVideo) {
                        detectTapGestures(
                            onLongPress = {
                                if (liveClipFile != null) isPlayingLive = true
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (!liveMode.loop) isPlayingLive = false
                            }
                        )
                    }
                }
        ) {
            if (media.isVideo) {
                InlineVideoPlayer(
                    uri = media.uri,
                    filePath = null,
                    loop = false,
                    playbackSpeed = 1f,
                    playing = isPlayingVideo,
                    onComplete = { isPlayingVideo = false },
                    modifier = Modifier.fillMaxSize()
                )
                if (!isPlayingVideo) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .clickable { isPlayingVideo = true }
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                }
            } else {
                // Still photo layer
                val composeColorFilter = remember(selectedStyle, compareOriginal) {
                    if (compareOriginal || selectedStyle == PhotographicStyle.ORIGINAL) null
                    else {
                        val m = ColorPipeline.buildColorMatrix(selectedStyle)
                        ColorFilter.colorMatrix(ColorMatrix(m.array))
                    }
                }

                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = media.displayName,
                        contentScale = ContentScale.Fit,
                        colorFilter = composeColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = liveZoom
                                scaleY = liveZoom
                            }
                    )
                }

                // Live Photo overlay video player
                val clip = liveClipFile
                if (isPlayingLive && clip != null) {
                    InlineVideoPlayer(
                        uri = null,
                        filePath = clip.absolutePath,
                        loop = liveMode.loop,
                        playbackSpeed = liveMode.speed,
                        playing = true,
                        onComplete = {
                            if (!liveMode.loop) isPlayingLive = false
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = liveZoom
                                scaleY = liveZoom
                            }
                    )
                }

                // Hint pill for Live Photos
                if (media.isLivePhoto && !isPlayingLive && !showEditor && liveClipFile != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.58f))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = strings.liveHoldHint,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                }

                // Feedback message
                infoMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(LuminaGold)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(msg, color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Optional Live Effect selector bar
        if (media.isLivePhoto && !media.isVideo && !showEditor) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                LiveSpeedMode.entries.forEach { m ->
                    val active = liveMode == m
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) LuminaGold else Color.White.copy(alpha = 0.12f))
                            .clickable {
                                liveMode = m
                                if (liveClipFile != null) isPlayingLive = true
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isAr) m.labelAr else m.labelEn,
                            color = if (active) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Optional post-capture Photographic Style Editor
        AnimatedVisibility(visible = showEditor && !media.isVideo) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LuminaSurface)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    PhotographicStyle.entries.forEach { style ->
                        val active = style == selectedStyle
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) LuminaGold else Color.White.copy(alpha = 0.1f))
                                .clickable { selectedStyle = style }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isAr) style.labelAr else style.labelEn,
                                color = if (active) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, LuminaGlassBorder, RoundedCornerShape(10.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        compareOriginal = true
                                        tryAwaitRelease()
                                        compareOriginal = false
                                    }
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (compareOriginal) strings.originalLabel else strings.compareHold,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LuminaGold)
                            .clickable(enabled = !isSavingCopy && selectedStyle != PhotographicStyle.ORIGINAL) {
                                scope.launch {
                                    isSavingCopy = true
                                    val src = bitmap
                                    if (src != null) {
                                        val bytes = withContext(Dispatchers.Default) {
                                            val outBmp = ColorPipeline.applyStyleToBitmap(src, selectedStyle)
                                            val bos = ByteArrayOutputStream()
                                            outBmp.compress(Bitmap.CompressFormat.JPEG, 94, bos)
                                            if (outBmp !== src) outBmp.recycle()
                                            bos.toByteArray()
                                        }
                                        val saved = mediaRepository.savePhoto(bytes, false, null, "LUMINA_EDIT")
                                        if (saved != null) {
                                            infoMessage = strings.savedCopy
                                            onSavedCopy()
                                        }
                                    }
                                    isSavingCopy = false
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (isSavingCopy) strings.savingCopy else strings.saveCopy,
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Bottom Share / Delete bar
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(vertical = 8.dp)
        ) {
            IconButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = media.mimeType
                        putExtra(Intent.EXTRA_STREAM, media.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, strings.share))
                }
            ) {
                Icon(Icons.Rounded.Share, contentDescription = strings.share, tint = Color.White)
            }
            IconButton(onClick = { showDeleteDialog = true }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = LuminaRed)
            }
        }
    }

    if (showInfoDialog) {
        val info = exifInfo
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = LuminaSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(strings.detailsTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(media.displayName, fontSize = 12.sp, color = LuminaGold)
                    if (info != null) {
                        Text("${info.width} × ${info.height}  •  ${formatBytes(info.sizeBytes)}", fontSize = 13.sp)
                        if (info.isLivePhoto) Text("Live Photo / Motion Photo v2", fontSize = 13.sp, color = LuminaGold)
                        info.device?.let { Text(it, fontSize = 13.sp) }
                        val meta = listOfNotNull(info.aperture, info.shutter, info.iso?.let { "ISO $it" }, info.focalLength)
                            .joinToString("  •  ")
                        if (meta.isNotBlank()) Text(meta, fontSize = 13.sp)
                        info.dateTime?.let { Text(it, fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text(strings.close, color = LuminaGold)
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = LuminaSurface,
            titleContentColor = Color.White,
            title = { Text(strings.deleteConfirmTitle) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    scope.launch {
                        if (mediaRepository.deleteMedia(media)) {
                            onDeleted()
                        }
                    }
                }) {
                    Text(strings.delete, color = LuminaRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(strings.cancel, color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun InlineVideoPlayer(
    uri: Uri?,
    filePath: String?,
    loop: Boolean,
    playbackSpeed: Float,
    playing: Boolean,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(uri, filePath, loop, playbackSpeed) {
        onDispose {
            try {
                player?.stop()
                player?.release()
            } catch (_: Exception) { }
            player = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        try {
                            val mp = MediaPlayer().apply {
                                setSurface(Surface(surface))
                                if (filePath != null) {
                                    setDataSource(filePath)
                                } else if (uri != null) {
                                    setDataSource(context, uri)
                                }
                                isLooping = loop
                                setOnPreparedListener {
                                    try {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && playbackSpeed != 1f) {
                                            it.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
                                        }
                                    } catch (_: Exception) { }
                                    if (playing) it.start()
                                }
                                setOnCompletionListener {
                                    if (!loop) onComplete()
                                }
                                prepareAsync()
                            }
                            player = mp
                        } catch (_: Exception) {
                            onComplete()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        try {
                            player?.stop()
                            player?.release()
                        } catch (_: Exception) { }
                        player = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 KB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}
