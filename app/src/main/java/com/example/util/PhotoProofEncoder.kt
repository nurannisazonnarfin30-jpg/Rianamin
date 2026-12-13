package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

data class EncodedPhoto(
    val base64: String,
    val byteSize: Int,
    val width: Int,
    val height: Int
)

object PhotoProofEncoder {

    private const val MAX_LONG_EDGE = 960
    private const val FALLBACK_LONG_EDGE = 720
    private const val TARGET_MAX_BYTES = 165_000
    private const val MAX_BASE64_LENGTH = 340_000

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "bukti_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun encodeUriToBase64Jpeg(context: Context, uri: Uri): Result<EncodedPhoto> {
        return runCatching {
            val resolver = context.contentResolver

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: error("Tidak dapat membuka file gambar.")

            require(boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                "File yang dipilih bukan gambar yang valid."
            }

            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_LONG_EDGE)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Gagal membaca gambar.")

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented !== decoded) decoded.recycle()

            val primaryScaled = scaleDownIfNeeded(oriented, MAX_LONG_EDGE)
            if (primaryScaled !== oriented) oriented.recycle()

            var workingBitmap = primaryScaled
            var compressedBytes = compressWithinBudget(workingBitmap, TARGET_MAX_BYTES)

            if (compressedBytes.size > TARGET_MAX_BYTES) {
                val smaller = scaleDownIfNeeded(workingBitmap, FALLBACK_LONG_EDGE)
                if (smaller !== workingBitmap) {
                    workingBitmap.recycle()
                    workingBitmap = smaller
                }
                compressedBytes = compressWithinBudget(workingBitmap, TARGET_MAX_BYTES)
            }

            val width = workingBitmap.width
            val height = workingBitmap.height
            workingBitmap.recycle()

            val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
            require(base64.length in 16..MAX_BASE64_LENGTH) {
                "Ukuran foto terlalu besar setelah dikompresi. Pilih foto lain yang lebih ringan."
            }

            EncodedPhoto(
                base64 = base64,
                byteSize = compressedBytes.size,
                width = width,
                height = height
            )
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var inSampleSize = 1
        val longEdge = maxOf(width, height)
        while ((longEdge / inSampleSize) > maxEdge * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longEdge.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun compressWithinBudget(bitmap: Bitmap, targetBytes: Int): ByteArray {
        val qualities = listOf(80, 68, 55, 42, 32)
        var lastBytes = ByteArray(0)
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            lastBytes = out.toByteArray()
            if (lastBytes.size <= targetBytes) {
                return lastBytes
            }
        }
        return lastBytes
    }
}
