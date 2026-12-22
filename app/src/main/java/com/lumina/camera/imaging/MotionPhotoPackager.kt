package com.lumina.camera.imaging

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Packages a JPEG still + MP4 motion clip into a standards-compatible Android / Google Motion Photo v2
 * (XMP GCamera:MotionPhoto metadata + Container:Directory + appended MP4 bytes).
 * Recognized by Google Photos, Samsung Gallery, and Lumina Camera's built-in Live Photo player.
 */
object MotionPhotoPackager {

    private const val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000"
    private val MP4_FTYP = byteArrayOf('f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())

    fun packageMotionPhoto(jpegBytes: ByteArray, mp4File: File): ByteArray {
        if (!mp4File.exists() || mp4File.length() == 0L) return jpegBytes
        val mp4Bytes = mp4File.readBytes()
        val videoLength = mp4Bytes.size

        val xmpXml = """
            <x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
              <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                <rdf:Description rdf:about=""
                    xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
                    xmlns:Container="http://ns.google.com/photos/1.0/container/"
                    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
                    GCamera:MotionPhoto="1"
                    GCamera:MotionPhotoVersion="1"
                    GCamera:MotionPhotoPresentationTimestampUs="0"
                    GCamera:MicroVideo="1"
                    GCamera:MicroVideoVersion="1"
                    GCamera:MicroVideoOffset="$videoLength"
                    GCamera:MicroVideoPresentationTimestampUs="0">
                  <Container:Directory>
                    <rdf:Seq>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item
                            Item:Mime="image/jpeg"
                            Item:Semantic="Primary"
                            Item:Length="0"
                            Item:Padding="0"/>
                      </rdf:li>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item
                            Item:Mime="video/mp4"
                            Item:Semantic="MotionPhoto"
                            Item:Length="$videoLength"
                            Item:Padding="0"/>
                      </rdf:li>
                    </rdf:Seq>
                  </Container:Directory>
                </rdf:Description>
              </rdf:RDF>
            </x:xmpmeta>
        """.trimIndent()

        val xmpPayload = (XMP_HEADER + xmpXml).toByteArray(StandardCharsets.UTF_8)
        val jpegWithXmp = insertApp1XmpSegment(jpegBytes, xmpPayload)

        val out = ByteArrayOutputStream(jpegWithXmp.size + mp4Bytes.size)
        out.write(jpegWithXmp)
        out.write(mp4Bytes)
        return out.toByteArray()
    }

    /**
     * Checks if raw JPEG bytes contain an embedded MP4 Motion Photo trailer.
     */
    fun extractEmbeddedMp4ToFile(jpegBytes: ByteArray, destFile: File): Boolean {
        // Look for the MP4 ftyp box near the end of the JPEG
        val ftypIdx = findLastFtyp(jpegBytes)
        if (ftypIdx < 4) return false
        val startIdx = ftypIdx - 4
        if (jpegBytes.size - startIdx < 512) return false
        return try {
            destFile.outputStream().use { it.write(jpegBytes, startIdx, jpegBytes.size - startIdx) }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun hasEmbeddedMotionPhoto(jpegBytes: ByteArray): Boolean {
        return findLastFtyp(jpegBytes) >= 4
    }

    private fun insertApp1XmpSegment(jpeg: ByteArray, xmpPayload: ByteArray): ByteArray {
        if (jpeg.size < 4 || jpeg[0] != 0xFF.toByte() || jpeg[1] != 0xD8.toByte()) {
            return jpeg
        }
        val segmentLength = xmpPayload.size + 2
        if (segmentLength > 65535) return jpeg

        val out = ByteArrayOutputStream(jpeg.size + segmentLength + 2)
        // SOI marker
        out.write(0xFF)
        out.write(0xD8)
        // APP1 marker
        out.write(0xFF)
        out.write(0xE1)
        out.write((segmentLength shr 8) and 0xFF)
        out.write(segmentLength and 0xFF)
        out.write(xmpPayload)
        // Rest of JPEG
        out.write(jpeg, 2, jpeg.size - 2)
        return out.toByteArray()
    }

    private fun findLastFtyp(bytes: ByteArray): Int {
        val searchLimit = maxOf(0, bytes.size - 20 * 1024 * 1024)
        for (i in bytes.size - 8 downTo searchLimit) {
            if (bytes[i] == MP4_FTYP[0] &&
                bytes[i + 1] == MP4_FTYP[1] &&
                bytes[i + 2] == MP4_FTYP[2] &&
                bytes[i + 3] == MP4_FTYP[3]
            ) {
                return i
            }
        }
        return -1
    }
}
