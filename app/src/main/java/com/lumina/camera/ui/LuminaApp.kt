package com.lumina.camera.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.lumina.camera.data.AppPreferences
import com.lumina.camera.data.MediaRepository
import com.lumina.camera.model.CapturedMedia
import com.lumina.camera.ui.screens.CameraScreen
import com.lumina.camera.ui.screens.GalleryScreen
import com.lumina.camera.ui.screens.MediaViewerScreen
import com.lumina.camera.ui.screens.PermissionScreen
import com.lumina.camera.ui.strings.stringsFor
import com.lumina.camera.ui.theme.LuminaCameraTheme
import kotlinx.coroutines.launch

private enum class AppRoute { CAMERA, GALLERY, VIEWER }

@Composable
fun LuminaApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val appPreferences = remember { AppPreferences(context) }
    val mediaRepository = remember { MediaRepository(context) }

    var prefs by remember { mutableStateOf(appPreferences.load()) }
    val strings = remember(prefs.language) { stringsFor(prefs.language) }

    fun hasPerm(p: String): Boolean =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    var hasCameraPerm by remember { mutableStateOf(hasPerm(Manifest.permission.CAMERA)) }
    var hasAudioPerm by remember { mutableStateOf(hasPerm(Manifest.permission.RECORD_AUDIO)) }
    var askedOnce by remember { mutableStateOf(false) }

    var route by remember { mutableStateOf(AppRoute.CAMERA) }
    var mediaItems by remember { mutableStateOf<List<CapturedMedia>>(emptyList()) }
    var selectedMediaIndex by remember { mutableIntStateOf(0) }
    var lastThumbnail by remember { mutableStateOf<Bitmap?>(null) }

    fun refreshMedia() {
        scope.launch {
            val list = mediaRepository.listMedia()
            mediaItems = list
            lastThumbnail = list.firstOrNull()?.let { mediaRepository.loadThumbnail(it, 240) }
        }
    }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }.toTypedArray()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        askedOnce = true
        hasCameraPerm = result[Manifest.permission.CAMERA] == true || hasPerm(Manifest.permission.CAMERA)
        hasAudioPerm = result[Manifest.permission.RECORD_AUDIO] == true || hasPerm(Manifest.permission.RECORD_AUDIO)
        if (hasCameraPerm) refreshMedia()
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) {
            launcher.launch(permissionsToRequest)
        } else {
            refreshMedia()
        }
    }

    BackHandler(enabled = route != AppRoute.CAMERA) {
        route = when (route) {
            AppRoute.VIEWER -> AppRoute.GALLERY
            AppRoute.GALLERY -> AppRoute.CAMERA
            AppRoute.CAMERA -> AppRoute.CAMERA
        }
    }

    LuminaCameraTheme {
        if (!hasCameraPerm) {
            PermissionScreen(
                strings = strings,
                showOpenSettings = askedOnce,
                onRequestPermissions = { launcher.launch(permissionsToRequest) },
                onOpenSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }
            )
        } else {
            when (route) {
                AppRoute.CAMERA -> {
                    CameraScreen(
                        prefs = prefs,
                        strings = strings,
                        hasAudioPermission = hasAudioPerm,
                        mediaRepository = mediaRepository,
                        lastThumbnail = lastThumbnail,
                        onUpdatePrefs = { updated ->
                            prefs = updated
                            appPreferences.save(updated)
                        },
                        onMediaSaved = { refreshMedia() },
                        onOpenGallery = {
                            refreshMedia()
                            route = AppRoute.GALLERY
                        }
                    )
                }
                AppRoute.GALLERY -> {
                    GalleryScreen(
                        items = mediaItems,
                        mediaRepository = mediaRepository,
                        strings = strings,
                        onSelectItem = { idx ->
                            selectedMediaIndex = idx
                            route = AppRoute.VIEWER
                        },
                        onBack = { route = AppRoute.CAMERA }
                    )
                }
                AppRoute.VIEWER -> {
                    val item = mediaItems.getOrNull(selectedMediaIndex)
                    if (item == null) {
                        route = AppRoute.GALLERY
                    } else {
                        MediaViewerScreen(
                            media = item,
                            mediaRepository = mediaRepository,
                            strings = strings,
                            onDeleted = {
                                refreshMedia()
                                route = AppRoute.GALLERY
                            },
                            onSavedCopy = { refreshMedia() },
                            onBack = { route = AppRoute.GALLERY }
                        )
                    }
                }
            }
        }
    }
}
