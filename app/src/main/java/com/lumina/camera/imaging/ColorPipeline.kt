package com.lumina.camera.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.exifinterface.media.ExifInterface
import com.lumina.camera.model.AspectRatioMode
import com.lumina.camera.model.PhotographicStyle
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object ColorPipeline {

    /**
     * Build a live preview ColorMatrix reflecting the chosen Photographic Style plus user Tone & Warmth.
     */
    fun buildColorMatrix(
        style: PhotographicStyle,
        toneAdjust: Float = 0f,
        warmthAdjust: Float = 0f,
        nightBoost: Boolean = false
    ): ColorMatrix {
        val matrix = ColorMatrix()

        val effectiveSat = if (style.monochrome) 0f else (style.saturation).coerceIn(0f, 1.8f)
        val satMatrix = ColorMatrix().apply { setSaturation(effectiveSat) }
        matrix.postConcat(satMatrix)

        val effectiveContrast = (style.contrast + toneAdjust * 0.14f + if (nightBoost) 0.06f else 0f).coerceIn(0.6f, 1.7f)
        val effectiveBrightness = (style.brightness + toneAdjust * 0.08f + if (nightBoost) 0.07f else 0f) * 255f
        val translate = (1f - effectiveContrast) * 127.5f + effectiveBrightness

        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                effectiveContrast, 0f, 0f, 0f, translate,
                0f, effectiveContrast, 0f, 0f, translate,
                0f, 0f, effectiveContrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(contrastMatrix)

        val w = (style.warmth + warmthAdjust * 0.18f).coerceIn(-0.45f, 0.45f)
        val rGain = (1f + w * 0.42f).coerceIn(0.75f, 1.35f)
        val gGain = (1f + w * 0.10f + style.tintGreenMagenta).coerceIn(0.8f, 1.25f)
        val bGain = (1f - w * 0.45f).coerceIn(0.70f, 1.35f)

        val wbMatrix = ColorMatrix(
            floatArrayOf(
                rGain, 0f, 0f, 0f, (w * 12f),
                0f, gGain, 0f, 0f, (w * 3f),
                0f, 0f, bGain, 0f, (-w * 10f),
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(wbMatrix)
        return matrix
    }

    /**
     * Full processing pipeline for captured JPEG:
     * 1. Decode with proper EXIF orientation & optional front-camera mirroring
     * 2. Crop to target aspect ratio (4:3, 16:9, 1:1)
     * 3. Apply Smart HDR tone LUT (shadow lift + highlight roll-off + gentle S-curve)
     * 4. Apply Photographic Style + Tone/Warmth grading
     * 5. Optional Portrait soft optical bokeh fallback or Night shadow lift
     * 6. Encode crisp high-quality JPEG
     */
    fun processCapturedFile(
        sourceFile: File,
        style: PhotographicStyle,
        toneAdjust: Float,
        warmthAdjust: Float,
        smartHdr: Boolean,
        aspectRatio: AspectRatioMode,
        mirrorHorizontal: Boolean,
        applySoftPortraitBokeh: Boolean,
        applyNightBoost: Boolean,
        jpegQuality: Int = 94
    ): ByteArray {
        val exif = try {
            ExifInterface(sourceFile.absolutePath)
        } catch (_: Exception) {
            null
        }
        val orientation = exif?.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        ) ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
        val maxDim = 4096
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
            ?: return sourceFile.readBytes()

        var bitmap = applyExifTransform(rawBitmap, orientation, mirrorHorizontal)
        if (bitmap !== rawBitmap) rawBitmap.recycle()

        val cropped = cropToAspectRatio(bitmap, aspectRatio)
        if (cropped !== bitmap) {
            bitmap.recycle()
            bitmap = cropped
        }

        val shouldGrade = style != PhotographicStyle.ORIGINAL ||
            smartHdr ||
            abs(toneAdjust) > 0.01f ||
            abs(warmthAdjust) > 0.01f ||
            applyNightBoost

        if (shouldGrade) {
            val graded = applyColorAndToneLut(
                src = bitmap,
                style = style,
                toneAdjust = toneAdjust,
                warmthAdjust = warmthAdjust,
                smartHdr = smartHdr,
                nightBoost = applyNightBoost
            )
            if (graded !== bitmap) {
                bitmap.recycle()
                bitmap = graded
            }
        }

        if (applySoftPortraitBokeh) {
            val bokeh = applyNaturalPortraitBlur(bitmap)
            if (bokeh !== bitmap) {
                bitmap.recycle()
                bitmap = bokeh
            }
        }

        val out = ByteArrayOutputStream(2 * 1024 * 1024)
        bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(82, 98), out)
        bitmap.recycle()
        return out.toByteArray()
    }

    /**
     * Re-process an existing bitmap quickly for the Gallery editor preview / Save Copy.
     */
    fun applyStyleToBitmap(
        source: Bitmap,
        style: PhotographicStyle,
        toneAdjust: Float = 0f,
        warmthAdjust: Float = 0f,
        smartHdr: Boolean = false
    ): Bitmap {
        return applyColorAndToneLut(source, style, toneAdjust, warmthAdjust, smartHdr, false)
    }

    private fun applyExifTransform(src: Bitmap, orientation: Int, mirror: Boolean): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f)
                m.postScale(-1f, 1f)
            }
        }
        if (mirror) {
            m.postScale(-1f, 1f)
        }
        if (m.isIdentity) return src
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    private fun cropToAspectRatio(src: Bitmap, aspect: AspectRatioMode): Bitmap {
        val w = src.width
        val h = src.height
        val isPortrait = h >= w
        val targetRatio = if (isPortrait) aspect.ratio else (1f / aspect.ratio)
        val currentRatio = w.toFloat() / h.toFloat()

        if (abs(currentRatio - targetRatio) < 0.03f) return src

        return if (currentRatio > targetRatio) {
            val newW = (h * targetRatio).roundToInt().coerceIn(1, w)
            val startX = (w - newW) / 2
            Bitmap.createBitmap(src, startX, 0, newW, h)
        } else {
            val newH = (w / targetRatio).roundToInt().coerceIn(1, h)
            val startY = (h - newH) / 2
            Bitmap.createBitmap(src, 0, startY, w, newH)
        }
    }

    /**
     * Combines an iPhone-like tone curve LUT (shadow lift + highlight roll-off) with the ColorMatrix.
     */
    private fun applyColorAndToneLut(
        src: Bitmap,
        style: PhotographicStyle,
        toneAdjust: Float,
        warmthAdjust: Float,
        smartHdr: Boolean,
        nightBoost: Boolean
    ): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                buildColorMatrix(style, toneAdjust, warmthAdjust, nightBoost)
            )
        }
        canvas.drawBitmap(src, 0f, 0f, paint)

        val shadowLift = (style.shadowLift + (if (smartHdr) 0.07f else 0f) + if (nightBoost) 0.14f else 0f)
            .coerceIn(0f, 0.30f)
        val highlightRoll = (style.highlightRoll + if (smartHdr) 0.08f else 0f)
            .coerceIn(0f, 0.25f)

        if (shadowLift > 0.005f || highlightRoll > 0.005f) {
            val lut = IntArray(256)
            val gamma = (1.0 - shadowLift * 0.65).coerceIn(0.68, 1.0)
            for (i in 0..255) {
                var x = i / 255.0
                // Gentle shadow lift curve
                x = x.pow(gamma)
                // Soft highlight compression near whites (mimics Smart HDR highlight recovery)
                if (highlightRoll > 0f && x > 0.62) {
                    val t = (x - 0.62) / 0.38
                    x -= highlightRoll * 0.22 * t * t
                }
                // Lift deep blacks ever so slightly only in Night mode for shadow detail
                if (nightBoost) {
                    x = x * 0.96 + 0.02
                }
                lut[i] = (x * 255.0).roundToInt().coerceIn(0, 255)
            }

            val w = out.width
            val h = out.height
            val row = IntArray(w)
            for (y in 0 until h) {
                out.getPixels(row, 0, w, 0, y, w, 1)
                for (x in 0 until w) {
                    val p = row[x]
                    val a = p and 0xFF000000.toInt()
                    val r = lut[(p shr 16) and 0xFF]
                    val g = lut[(p shr 8) and 0xFF]
                    val b = lut[p and 0xFF]
                    row[x] = a or (r shl 16) or (g shl 8) or b
                }
                out.setPixels(row, 0, w, 0, y, w, 1)
            }
        }
        return out
    }

    /**
     * Soft optical bokeh fallback when a device doesn't expose vendor hardware Bokeh extension.
     * Downscales + runs a fast multi-pass box blur, then blends smoothly outside the center focus oval.
     */
    private fun applyNaturalPortraitBlur(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val scale = 0.12f
        val sw = max(32, (w * scale).roundToInt())
        val sh = max(32, (h * scale).roundToInt())

        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val blurredSmall = fastBoxBlur(small, radius = 4)
        small.recycle()
        val blurred = Bitmap.createScaledBitmap(blurredSmall, w, h, true)
        blurredSmall.recycle()

        // Create masked sharp foreground layer
        val sharpMasked = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(sharpMasked)
        maskCanvas.drawBitmap(src, 0f, 0f, null)

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = RadialGradient(
                w * 0.5f,
                h * 0.44f,
                min(w, h) * 0.56f,
                intArrayOf(0xFFFFFFFF.toInt(), 0xEEFFFFFF.toInt(), 0x44FFFFFF.toInt(), 0x00FFFFFF),
                floatArrayOf(0f, 0.52f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        maskCanvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), maskPaint)

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(result)
        outCanvas.drawBitmap(blurred, 0f, 0f, null)
        outCanvas.drawBitmap(sharpMasked, 0f, 0f, null)
        blurred.recycle()
        sharpMasked.recycle()
        return result
    }

    private fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val div = radius * 2 + 1

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val rowOff = y * w
                for (i in -radius..radius) {
                    val p = pixels[rowOff + i.coerceIn(0, w - 1)]
                    rSum += (p shr 16) and 0xFF
                    gSum += (p shr 8) and 0xFF
                    bSum += p and 0xFF
                }
                for (x in 0 until w) {
                    temp[rowOff + x] = (0xFF shl 24) or
                        ((rSum / div) shl 16) or
                        ((gSum / div) shl 8) or
                        (bSum / div)
                    val outIdx = (x - radius).coerceIn(0, w - 1)
                    val inIdx = (x + radius + 1).coerceIn(0, w - 1)
                    val pOut = pixels[rowOff + outIdx]
                    val pIn = pixels[rowOff + inIdx]
                    rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                    gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                    bSum += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val p = temp[i.coerceIn(0, h - 1) * w + x]
                    rSum += (p shr 16) and 0xFF
                    gSum += (p shr 8) and 0xFF
                    bSum += p and 0xFF
                }
                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or
                        ((rSum / div) shl 16) or
                        ((gSum / div) shl 8) or
                        (bSum / div)
                    val outIdx = (y - radius).coerceIn(0, h - 1)
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1)
                    val pOut = temp[outIdx * w + x]
                    val pIn = temp[inIdx * w + x]
                    rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                    gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                    bSum += (pIn and 0xFF) - (pOut and 0xFF)
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }
}
