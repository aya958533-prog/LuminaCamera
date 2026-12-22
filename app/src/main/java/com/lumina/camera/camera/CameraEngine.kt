package com.lumina.camera.camera

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.util.Log
import android.util.Range
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.lumina.camera.model.AspectRatioMode
import com.lumina.camera.model.CaptureMode
import com.lumina.camera.model.DeviceCameraInfo
import com.lumina.camera.model.FlashMode
import com.lumina.camera.model.ProSettings
import com.lumina.camera.model.VideoQualityOption
import com.lumina.camera.model.WhiteBalanceMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class CameraEngine(private val context: Context) {

    private val tag = "LuminaCameraEngine"
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var activeCamera: Camera? = null
    private var previewUseCase: Preview? = null
    private var imageCaptureUseCase: ImageCapture? = null
    private var videoCaptureUseCase: VideoCapture<Recorder>? = null
    private var activeVideoRecording: Recording? = null
    private var activeLiveRecording: Recording? = null
    private var isUsingVendorExtension: Boolean = false
    private var activeExtensionMode: Int = ExtensionMode.NONE

    var currentInfo: DeviceCameraInfo = DeviceCameraInfo()
        private set

    fun isVendorExtensionActive(mode: Int): Boolean =
        isUsingVendorExtension && activeExtensionMode == mode

    @SuppressLint("RestrictedApi")
    @OptIn(ExperimentalCamera2Interop::class)
    suspend fun initialize(): Boolean = withContext(Dispatchers.Main) {
        try {
            val provider: ProcessCameraProvider = suspendCoroutine { cont ->
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    try {
                        cont.resume(future.get())
                    } catch (e: Exception) {
                        Log.e(tag, "Provider init failed", e)
                        cont.resumeWith(Result.failure(e))
                    }
                }, mainExecutor)
            }
            cameraProvider = provider

            extensionsManager = try {
                suspendCoroutine<ExtensionsManager?> { cont ->
                    val extFuture = ExtensionsManager.getInstanceAsync(context, provider)
                    extFuture.addListener({
                        try {
                            cont.resume(extFuture.get())
                        } catch (e: Exception) {
                            Log.w(tag, "Extensions unavailable", e)
                            cont.resume(null)
                        }
                    }, mainExecutor)
                }
            } catch (_: Exception) {
                null
            }
            true
        } catch (e: Exception) {
            Log.e(tag, "Camera initialization error", e)
            false
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    suspend fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CaptureMode,
        lensFacing: Int,
        aspectRatio: AspectRatioMode,
        flashMode: FlashMode,
        livePhotoEnabled: Boolean,
        smartHdrEnabled: Boolean,
        videoQuality: VideoQualityOption,
        videoStabilization: Boolean,
        onReady: (DeviceCameraInfo) -> Unit,
        onZoomChanged: (Float) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.Main) {
        val provider = cameraProvider ?: run {
            onError("Camera provider not ready")
            return@withContext
        }

        // Stop any running live/video capture cleanly before rebinding
        activeLiveRecording?.stop()
        activeLiveRecording = null

        val baseSelector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()

        val hasFront = try {
            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        } catch (_: Exception) {
            false
        }

        // Decide whether to activate a vendor extension (Bokeh / Night / HDR)
        val extMgr = extensionsManager
        val supportsHdr = extMgr?.isExtensionAvailable(baseSelector, ExtensionMode.HDR) == true
        val supportsBokeh = extMgr?.isExtensionAvailable(baseSelector, ExtensionMode.BOKEH) == true
        val supportsNight = extMgr?.isExtensionAvailable(baseSelector, ExtensionMode.NIGHT) == true

        val desiredExtension = when {
            mode == CaptureMode.PORTRAIT && supportsBokeh -> ExtensionMode.BOKEH
            mode == CaptureMode.NIGHT && supportsNight -> ExtensionMode.NIGHT
            mode == CaptureMode.PHOTO && !livePhotoEnabled && smartHdrEnabled && supportsHdr -> ExtensionMode.HDR
            else -> ExtensionMode.NONE
        }

        val finalSelector = if (desiredExtension != ExtensionMode.NONE && extMgr != null) {
            try {
                isUsingVendorExtension = true
                activeExtensionMode = desiredExtension
                extMgr.getExtensionEnabledCameraSelector(baseSelector, desiredExtension)
            } catch (_: Exception) {
                isUsingVendorExtension = false
                activeExtensionMode = ExtensionMode.NONE
                baseSelector
            }
        } else {
            isUsingVendorExtension = false
            activeExtensionMode = ExtensionMode.NONE
            baseSelector
        }

        val preferredRatio = when (aspectRatio) {
            AspectRatioMode.RATIO_16_9 -> AspectRatio.RATIO_16_9
            else -> AspectRatio.RATIO_4_3
        }
        val resolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(
                AspectRatioStrategy(preferredRatio, AspectRatioStrategy.FALLBACK_RULE_AUTO)
            )
            .build()

        val preview = Preview.Builder()
            .setResolutionSelector(resolutionSelector)
            .setTargetRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
            .build().apply {
                setSurfaceProvider(previewView.surfaceProvider)
            }

        val imageCapture = ImageCapture.Builder()
            .setResolutionSelector(resolutionSelector)
            .setCaptureMode(
                if (mode == CaptureMode.NIGHT || mode == CaptureMode.PORTRAIT)
                    ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                else
                    ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            )
            .setFlashMode(mapFlashMode(flashMode))
            .setTargetRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
            .build()

        val needsVideoStream = (mode == CaptureMode.VIDEO) ||
            (mode == CaptureMode.PHOTO && livePhotoEnabled && !isUsingVendorExtension)

        val videoCapture = if (needsVideoStream) {
            val qualityPref = if (mode == CaptureMode.VIDEO && videoQuality == VideoQualityOption.UHD_4K) {
                QualitySelector.fromOrderedList(
                    listOf(Quality.UHD, Quality.FHD, Quality.HD),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                )
            } else {
                // Keep Live Photo clips crisp & fast (FHD/HD) for tiny files and smooth playback
                QualitySelector.fromOrderedList(
                    listOf(if (mode == CaptureMode.VIDEO) Quality.FHD else Quality.HD, Quality.HD, Quality.SD),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
            }
            val recorder = Recorder.Builder()
                .setQualitySelector(qualityPref)
                .build()
            VideoCapture.Builder(recorder)
                .setTargetRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
                .build()
        } else null

        val useCases = mutableListOf<UseCase>(preview, imageCapture)
        if (videoCapture != null) useCases.add(videoCapture)

        try {
            provider.unbindAll()
            val camera = try {
                provider.bindToLifecycle(lifecycleOwner, finalSelector, *useCases.toTypedArray())
            } catch (e: Exception) {
                // Fallback 1: If 3 concurrent use cases failed, drop VideoCapture cleanly
                if (videoCapture != null && mode != CaptureMode.VIDEO) {
                    Log.w(tag, "3-stream bind failed, falling back to Preview + ImageCapture", e)
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, baseSelector, preview, imageCapture)
                } else if (isUsingVendorExtension) {
                    Log.w(tag, "Vendor extension bind failed, falling back to base selector", e)
                    isUsingVendorExtension = false
                    activeExtensionMode = ExtensionMode.NONE
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, baseSelector, preview, imageCapture)
                } else {
                    throw e
                }
            }

            activeCamera = camera
            previewUseCase = preview
            imageCaptureUseCase = imageCapture
            videoCaptureUseCase = if (videoCapture != null && provider.isBound(videoCapture)) videoCapture else null

            // Torch mode support
            camera.cameraControl.enableTorch(flashMode == FlashMode.TORCH && camera.cameraInfo.hasFlashUnit())

            // Observe live zoom ratio
            camera.cameraInfo.zoomState.observe(lifecycleOwner) { state ->
                state?.let { onZoomChanged(it.zoomRatio) }
            }

            val info = extractDeviceInfo(
                camera = camera,
                hasFront = hasFront,
                supportsHdr = supportsHdr,
                supportsBokeh = supportsBokeh,
                supportsNight = supportsNight,
                videoStabilization = videoStabilization
            )
            currentInfo = info
            onReady(info)
        } catch (e: Exception) {
            Log.e(tag, "Failed to bind camera use cases", e)
            onError(e.localizedMessage ?: "Camera bind failed")
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun extractDeviceInfo(
        camera: Camera,
        hasFront: Boolean,
        supportsHdr: Boolean,
        supportsBokeh: Boolean,
        supportsNight: Boolean,
        videoStabilization: Boolean
    ): DeviceCameraInfo {
        val zoomState = camera.cameraInfo.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1f
        val maxZoom = (zoomState?.maxZoomRatio ?: 4f).coerceAtLeast(2f)
        val hasUltra = minZoom < 0.85f

        val stops = buildList {
            if (hasUltra) add(0.5f)
            add(1f)
            if (maxZoom >= 2f) add(2f)
            if (maxZoom >= 3f) add(3f)
            if (maxZoom >= 5f) add(5f)
        }

        val evState = camera.cameraInfo.exposureState
        val evRange = evState.exposureCompensationRange
        val evStep = evState.exposureCompensationStep.toFloat()

        var minIso = 50
        var maxIso = 3200
        var minExpNs = 1_000_000L / 4
        var maxExpNs = 1_000_000_000L
        var supportsManualSensor = false
        var supportsManualFocus = false
        var minFocusDiopter = 0f

        try {
            val cam2Info = Camera2CameraInfo.from(camera.cameraInfo)
            val isoRange: Range<Int>? = cam2Info.getCameraCharacteristic(
                CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE
            )
            val expRange: Range<Long>? = cam2Info.getCameraCharacteristic(
                CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE
            )
            val caps = cam2Info.getCameraCharacteristic(
                CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
            )
            val minFocus = cam2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
            ) ?: 0f

            if (isoRange != null && expRange != null) {
                minIso = isoRange.lower
                maxIso = isoRange.upper
                minExpNs = expRange.lower
                maxExpNs = expRange.upper
                supportsManualSensor = caps?.contains(
                    CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
                ) == true
            }
            if (minFocus > 0f) {
                supportsManualFocus = true
                minFocusDiopter = minFocus
            }
        } catch (_: Exception) { }

        val supports4k = try {
            val videoCaps = Recorder.getVideoCapabilities(camera.cameraInfo)
            videoCaps.isQualitySupported(Quality.UHD, androidx.camera.core.DynamicRange.SDR)
        } catch (_: Exception) {
            false
        }

        return DeviceCameraInfo(
            minZoom = minZoom,
            maxZoom = maxZoom,
            zoomStops = stops,
            hasFlash = camera.cameraInfo.hasFlashUnit(),
            hasFrontCamera = hasFront,
            hasUltrawide = hasUltra,
            supportsHdrExtension = supportsHdr,
            supportsBokehExtension = supportsBokeh,
            supportsNightExtension = supportsNight,
            supports4kVideo = supports4k,
            supportsVideoStabilization = videoStabilization,
            minEv = evRange.lower,
            maxEv = evRange.upper,
            evStep = if (evStep > 0f) evStep else 1f / 3f,
            minIso = minIso,
            maxIso = maxIso,
            minExposureNs = minExpNs,
            maxExposureNs = maxExpNs,
            supportsManualSensor = supportsManualSensor,
            supportsManualFocus = supportsManualFocus,
            minFocusDiopter = minFocusDiopter
        )
    }

    fun setFlashMode(flashMode: FlashMode) {
        imageCaptureUseCase?.flashMode = mapFlashMode(flashMode)
        activeCamera?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(flashMode == FlashMode.TORCH)
            }
        }
    }

    fun setZoomRatio(ratio: Float) {
        val cam = activeCamera ?: return
        val clamped = ratio.coerceIn(currentInfo.minZoom, currentInfo.maxZoom)
        cam.cameraControl.setZoomRatio(clamped)
    }

    fun setExposureIndex(index: Int) {
        val cam = activeCamera ?: return
        val clamped = index.coerceIn(currentInfo.minEv, currentInfo.maxEv)
        cam.cameraControl.setExposureCompensationIndex(clamped)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float, lockAeAf: Boolean) {
        val cam = activeCamera ?: return
        val factory = previewView.meteringPointFactory
        val point = factory.createPoint(x, y)
        val flags = FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        val actionBuilder = FocusMeteringAction.Builder(point, flags)
        if (lockAeAf) {
            actionBuilder.disableAutoCancel()
        } else {
            actionBuilder.setAutoCancelDuration(4, TimeUnit.SECONDS)
        }
        cam.cameraControl.startFocusAndMetering(actionBuilder.build())
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyProSettings(settings: ProSettings) {
        val cam = activeCamera ?: return
        val cam2Control = Camera2CameraControl.from(cam.cameraControl)
        val builder = CaptureRequestOptions.Builder()

        // White balance
        val awbMode = when (settings.whiteBalance) {
            WhiteBalanceMode.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
            WhiteBalanceMode.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
            WhiteBalanceMode.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            WhiteBalanceMode.TUNGSTEN -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            WhiteBalanceMode.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
        }
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)

        // Manual ISO / Shutter if supported & chosen
        if (currentInfo.supportsManualSensor && (settings.iso != null || settings.shutterSpeedNs != null)) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            val iso = (settings.iso ?: 200).coerceIn(currentInfo.minIso, currentInfo.maxIso)
            val exp = (settings.shutterSpeedNs ?: (1_000_000_000L / 60))
                .coerceIn(currentInfo.minExposureNs, currentInfo.maxExposureNs)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
            builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exp)
        } else {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
        }

        // Manual focus distance if supported
        if (currentInfo.supportsManualFocus && settings.focusDistanceNormalized != null) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            val diopter = (settings.focusDistanceNormalized.coerceIn(0f, 1f)) * currentInfo.minFocusDiopter
            builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopter)
        } else {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
        }

        cam2Control.setCaptureRequestOptions(builder.build())
        setExposureIndex(settings.evIndex)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun resetAutoControls() {
        val cam = activeCamera ?: return
        try {
            val cam2Control = Camera2CameraControl.from(cam.cameraControl)
            cam2Control.clearCaptureRequestOptions()
            cam.cameraControl.setExposureCompensationIndex(0)
        } catch (_: Exception) { }
    }

    suspend fun captureStillPhoto(outputFile: File): Boolean = withContext(Dispatchers.Main) {
        val capture = imageCaptureUseCase ?: return@withContext false
        suspendCoroutine { cont ->
            val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
            capture.takePicture(
                outputOptions,
                ioExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        cont.resume(true)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(tag, "Image capture failed", exception)
                        cont.resume(false)
                    }
                }
            )
        }
    }

    /**
     * Records a short synchronized motion clip for Live Photo (Motion Photo).
     * Returns true when a valid MP4 file was written.
     */
    @SuppressLint("MissingPermission")
    suspend fun recordLiveMotionClip(
        outputFile: File,
        durationMs: Long,
        withAudio: Boolean,
        stillCaptureAction: suspend () -> Boolean
    ): Pair<Boolean, Boolean> = withContext(Dispatchers.Main) {
        val videoCap = videoCaptureUseCase
        if (videoCap == null) {
            val stillOk = stillCaptureAction()
            return@withContext stillOk to false
        }

        val finalized = CompletableDeferred<Boolean>()
        val started = CompletableDeferred<Boolean>()

        try {
            val outputOptions = FileOutputOptions.Builder(outputFile).build()
            var pending = videoCap.output.prepareRecording(context, outputOptions)
            if (withAudio) {
                try {
                    pending = pending.withAudioEnabled()
                } catch (_: Exception) { }
            }

            val recording = pending.start(mainExecutor) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> if (!started.isCompleted) started.complete(true)
                    is VideoRecordEvent.Finalize -> {
                        val ok = !event.hasError() && outputFile.exists() && outputFile.length() > 1024
                        if (!started.isCompleted) started.complete(false)
                        if (!finalized.isCompleted) finalized.complete(ok)
                    }
                }
            }
            activeLiveRecording = recording

            // Wait briefly for recording to actually begin (gives natural pre-motion lead-in)
            withTimeoutOrFalse(900L) { started.await() }
            delay(300L)

            // Capture the crisp high-resolution key still photo during the live clip
            val stillOk = stillCaptureAction()

            // Hold for remaining motion duration
            val remaining = (durationMs - 450L).coerceAtLeast(900L)
            delay(remaining)

            recording.stop()
            activeLiveRecording = null

            val clipOk = withTimeoutOrFalse(3000L) { finalized.await() }
            stillOk to clipOk
        } catch (e: Exception) {
            Log.w(tag, "Live clip recording failed, falling back to still only", e)
            activeLiveRecording?.stop()
            activeLiveRecording = null
            val stillOk = stillCaptureAction()
            stillOk to false
        }
    }

    @SuppressLint("MissingPermission")
    fun startVideoRecording(
        outputFile: File,
        withAudio: Boolean,
        onStarted: () -> Unit,
        onDurationTick: (Long) -> Unit,
        onFinished: (Boolean) -> Unit
    ) {
        val videoCap = videoCaptureUseCase ?: run {
            onFinished(false)
            return
        }
        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        var pending = videoCap.output.prepareRecording(context, outputOptions)
        if (withAudio) {
            try {
                pending = pending.withAudioEnabled()
            } catch (_: Exception) { }
        }
        activeVideoRecording = pending.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> onStarted()
                is VideoRecordEvent.Status -> {
                    val ms = event.recordingStats.recordedDurationNanos / 1_000_000L
                    onDurationTick(ms)
                }
                is VideoRecordEvent.Finalize -> {
                    val ok = !event.hasError() && outputFile.exists() && outputFile.length() > 1024
                    activeVideoRecording = null
                    onFinished(ok)
                }
            }
        }
    }

    fun pauseVideoRecording() {
        activeVideoRecording?.pause()
    }

    fun resumeVideoRecording() {
        activeVideoRecording?.resume()
    }

    fun stopVideoRecording() {
        activeVideoRecording?.stop()
    }

    fun isVideoRecordingActive(): Boolean = activeVideoRecording != null

    fun release() {
        activeVideoRecording?.stop()
        activeLiveRecording?.stop()
        cameraProvider?.unbindAll()
        ioExecutor.shutdown()
    }

    private fun mapFlashMode(mode: FlashMode): Int = when (mode) {
        FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashMode.ON -> ImageCapture.FLASH_MODE_ON
        FlashMode.OFF, FlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
    }

    private suspend fun withTimeoutOrFalse(timeoutMs: Long, block: suspend () -> Boolean): Boolean {
        return try {
            kotlinx.coroutines.withTimeout(timeoutMs) { block() }
        } catch (_: Exception) {
            false
        }
    }
}
