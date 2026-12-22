package com.lumina.camera.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import com.lumina.camera.imaging.MotionPhotoPackager
import com.lumina.camera.model.CapturedMedia
import com.lumina.camera.model.MediaExifInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaRepository(private val context: Context) {

    private val liveClipsDir = File(context.filesDir, "live_clips").apply { mkdirs() }
    private val folderName = "LuminaCamera"

    private val thumbnailCache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 12).toInt().coerceAtLeast(4096)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun timestampName(prefix: String, ext: String): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return "${prefix}_$fmt.$ext"
    }

    fun getLiveClipFile(displayName: String): File {
        val base = displayName.substringBeforeLast(".")
        return File(liveClipsDir, "$base.mp4")
    }

    suspend fun savePhoto(
        jpegBytes: ByteArray,
        isLivePhoto: Boolean,
        liveVideoSource: File?,
        prefix: String = "LUMINA"
    ): Uri? = withContext(Dispatchers.IO) {
        val displayName = timestampName(if (isLivePhoto) "LUMINA_LIVE" else prefix, "jpg")

        val finalBytes = if (isLivePhoto && liveVideoSource != null && liveVideoSource.exists()) {
            // Save fast companion clip for instant press-and-hold playback inside Lumina Gallery
            try {
                liveVideoSource.copyTo(getLiveClipFile(displayName), overwrite = true)
            } catch (_: Exception) { }
            // Also package standard Motion Photo v2 XMP for Google Photos / Samsung Gallery
            try {
                MotionPhotoPackager.packageMotionPhoto(jpegBytes, liveVideoSource)
            } catch (_: Exception) {
                jpegBytes
            }
        } else {
            jpegBytes
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/$folderName")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    folderName
                ).apply { mkdirs() }
                put(MediaStore.Images.Media.DATA, File(dir, displayName).absolutePath)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        return@withContext try {
            resolver.openOutputStream(uri)?.use { it.write(finalBytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    suspend fun saveVideo(sourceFile: File): Uri? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
        val displayName = timestampName("LUMINA_VID", "mp4")
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/$folderName")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    folderName
                ).apply { mkdirs() }
                put(MediaStore.Video.Media.DATA, File(dir, displayName).absolutePath)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        return@withContext try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    suspend fun listMedia(): List<CapturedMedia> = withContext(Dispatchers.IO) {
        val items = mutableListOf<CapturedMedia>()
        val resolver = context.contentResolver

        // Query images from DCIM/LuminaCamera
        val imgProj = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE
        )
        val imgSelection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Images.Media.DATA} LIKE ?"
        }
        val imgArgs = arrayOf("%$folderName%")

        try {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                imgProj,
                imgSelection,
                imgArgs,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: continue
                    val companion = getLiveClipFile(name)
                    val hasLive = companion.exists() || name.startsWith("LUMINA_LIVE_")
                    items.add(
                        CapturedMedia(
                            id = id,
                            uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
                            displayName = name,
                            mimeType = c.getString(mimeCol) ?: "image/jpeg",
                            isVideo = false,
                            dateAddedSec = c.getLong(dateCol),
                            width = c.getInt(wCol),
                            height = c.getInt(hCol),
                            sizeBytes = c.getLong(sCol),
                            isLivePhoto = hasLive,
                            liveVideoPath = if (companion.exists()) companion.absolutePath else null
                        )
                    )
                }
            }
        } catch (_: Exception) { }

        // Query videos from DCIM/LuminaCamera
        val vidProj = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION
        )
        val vidSelection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Video.Media.DATA} LIKE ?"
        }

        try {
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                vidProj,
                vidSelection,
                imgArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val sCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: continue
                    items.add(
                        CapturedMedia(
                            id = id,
                            uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                            displayName = name,
                            mimeType = c.getString(mimeCol) ?: "video/mp4",
                            isVideo = true,
                            dateAddedSec = c.getLong(dateCol),
                            width = c.getInt(wCol),
                            height = c.getInt(hCol),
                            sizeBytes = c.getLong(sCol),
                            durationMs = c.getLong(dCol)
                        )
                    )
                }
            }
        } catch (_: Exception) { }

        items.sortByDescending { it.dateAddedSec }
        items
    }

    suspend fun resolveLiveVideoFile(media: CapturedMedia): File? = withContext(Dispatchers.IO) {
        if (!media.isLivePhoto || media.isVideo) return@withContext null
        val companion = getLiveClipFile(media.displayName)
        if (companion.exists() && companion.length() > 512) return@withContext companion

        // Fallback: extract embedded MP4 from Motion Photo JPEG
        return@withContext try {
            val bytes = context.contentResolver.openInputStream(media.uri)?.use { it.readBytes() }
                ?: return@withContext null
            if (MotionPhotoPackager.extractEmbeddedMp4ToFile(bytes, companion)) companion else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadThumbnail(media: CapturedMedia, targetSize: Int = 360): Bitmap? = withContext(Dispatchers.IO) {
        val key = "${media.uri}_$targetSize"
        thumbnailCache.get(key)?.let { return@withContext it }

        val bmp = try {
            if (media.isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, media.uri)
                    val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    frame?.let { scaleDown(it, targetSize) }
                } finally {
                    retriever.release()
                }
            } else {
                decodeSampledBitmap(media.uri, targetSize)
            }
        } catch (_: Exception) {
            null
        }
        bmp?.let { thumbnailCache.put(key, it) }
        bmp
    }

    suspend fun loadFullBitmap(uri: Uri, maxDim: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
        try {
            decodeSampledBitmap(uri, maxDim)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readExifInfo(media: CapturedMedia): MediaExifInfo = withContext(Dispatchers.IO) {
        var iso: String? = null
        var shutter: String? = null
        var aperture: String? = null
        var focal: String? = null
        var dateTime: String? = null
        var device: String? = null

        if (!media.isVideo) {
            try {
                context.contentResolver.openInputStream(media.uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    shutter = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                        if (sec >= 1.0) String.format(Locale.US, "%.1fs", sec)
                        else "1/${(1.0 / sec).toInt()}s"
                    }
                    aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                    focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                        .takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f mm", it) }
                    dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME)
                    device = listOfNotNull(
                        exif.getAttribute(ExifInterface.TAG_MAKE),
                        exif.getAttribute(ExifInterface.TAG_MODEL)
                    ).joinToString(" ").ifBlank { null }
                }
            } catch (_: Exception) { }
        }
        MediaExifInfo(
            width = media.width,
            height = media.height,
            iso = iso,
            shutter = shutter,
            aperture = aperture,
            focalLength = focal,
            dateTime = dateTime,
            device = device,
            sizeBytes = media.sizeBytes,
            isLivePhoto = media.isLivePhoto
        )
    }

    suspend fun deleteMedia(media: CapturedMedia): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val rows = context.contentResolver.delete(media.uri, null, null)
            val companion = getLiveClipFile(media.displayName)
            if (companion.exists()) companion.delete()
            rows > 0
        } catch (_: Exception) {
            false
        }
    }

    private fun decodeSampledBitmap(uri: Uri, reqSize: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > reqSize * 2 || bounds.outHeight / sampleSize > reqSize * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = android.graphics.Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }
        val rotated = if (matrix.isIdentity) decoded else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        }
        return scaleDown(rotated, reqSize)
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val nw = (src.width * ratio).toInt().coerceAtLeast(1)
        val nh = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true).also {
            if (it !== src) src.recycle()
        }
    }
}
