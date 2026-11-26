package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import android.util.LruCache
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageUtils {

    private const val TAG = "ImageUtils"
    private const val MAX_DIMENSION_PX = 760
    private const val MAX_JPEG_BYTES = 210_000
    private const val DECODED_CACHE_BYTES = 6 * 1024 * 1024

    private val decodedPhotoCache = object : LruCache<String, ByteArray>(DECODED_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1)
    }

    private const val STALE_CAMERA_FILE_AGE_MS = 2 * 60 * 60 * 1000L

    fun createCameraImageFile(context: Context): File {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        pruneStaleTempFiles(cameraDir)
        return File.createTempFile("finding_${System.currentTimeMillis()}_", ".jpg", cameraDir)
    }

    fun getCameraFileUri(context: Context, photoFile: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile,
        )

    fun createCameraImageUri(context: Context): Uri {
        val photoFile = createCameraImageFile(context)
        return getCameraFileUri(context, photoFile)
    }

    fun deleteTempCameraFileIfOwned(context: Context, uri: Uri?) {
        if (uri == null) return
        runCatching {
            val cameraDir = File(context.cacheDir, "camera")
            if (!cameraDir.exists()) return
            val targetFile = when {
                uri.scheme == "file" && uri.path != null -> File(uri.path!!)
                uri.authority == "${context.packageName}.fileprovider" -> {
                    val fileName = uri.lastPathSegment ?: return
                    File(cameraDir, fileName)
                }
                else -> return
            }
            if (targetFile.parentFile?.canonicalPath == cameraDir.canonicalPath && targetFile.exists()) {
                targetFile.delete()
            }
        }
    }

    private fun pruneStaleTempFiles(cameraDir: File) {
        val cutoff = System.currentTimeMillis() - STALE_CAMERA_FILE_AGE_MS
        runCatching {
            cameraDir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeScaledBitmap(context, uri) ?: return@withContext null
            val resized = scaleDownIfNeeded(bitmap, MAX_DIMENSION_PX)
            if (resized !== bitmap) bitmap.recycle()

            val compressedBytes = compressToTargetSize(resized)
            resized.recycle()

            Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to compress image uri: $uri", t)
            null
        }
    }

    fun getCachedBase64Bytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        return decodedPhotoCache.get(cacheKeyFor(base64))
    }

    suspend fun decodeBase64ToBytesAsync(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        val key = cacheKeyFor(base64)
        decodedPhotoCache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeBase64ToBytes(base64)?.also { decoded ->
                decodedPhotoCache.put(key, decoded)
            }
        }
    }

    private fun cacheKeyFor(base64: String): String {
        val len = base64.length
        val prefix = base64.take(24)
        val suffix = base64.takeLast(24)
        return "$len:${base64.hashCode()}:$prefix:$suffix"
    }

    fun decodeBase64ToBytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        val key = cacheKeyFor(base64)
        decodedPhotoCache.get(key)?.let { return it }
        return try {
            Base64.decode(base64, Base64.DEFAULT).also { decoded ->
                decodedPhotoCache.put(key, decoded)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        val bytes = decodeBase64ToBytes(base64) ?: return null
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun openUriInputStream(context: Context, uri: Uri): InputStream? {
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                FileInputStream(File(uri.path!!))
            } else {
                context.contentResolver.openInputStream(uri)
            }
        } catch (_: Exception) {
            try {
                context.contentResolver.openInputStream(uri)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = if (uri.scheme == "file" && uri.path != null) {
                    ImageDecoder.createSource(File(uri.path!!))
                } else {
                    ImageDecoder.createSource(context.contentResolver, uri)
                }
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = max(w, h)
                    if (maxSide > MAX_DIMENSION_PX) {
                        val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            max(1, (w * scale).roundToInt()),
                            max(1, (h * scale).roundToInt()),
                        )
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "ImageDecoder failed for $uri, falling back to BitmapFactory", t)
            }
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openUriInputStream(context, uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }

        var sampleSize = 1
        if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
            while (boundsOpts.outWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
                boundsOpts.outHeight / sampleSize > MAX_DIMENSION_PX * 2
            ) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openUriInputStream(context, uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = try {
            openUriInputStream(context, uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        return applyExifOrientation(decoded, orientation)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val scale = maxDim.toFloat() / maxSide.toFloat()
        val newW = max(1, (bitmap.width * scale).roundToInt())
        val newH = max(1, (bitmap.height * scale).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun compressToTargetSize(bitmap: Bitmap): ByteArray {
        val workingBitmap = bitmap
        var quality = 74
        val out = ByteArrayOutputStream()
        while (true) {
            out.reset()
            workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (out.size() <= MAX_JPEG_BYTES || quality <= 36) {
                break
            }
            quality -= 12
        }
        if (out.size() > MAX_JPEG_BYTES) {
            val smaller = scaleDownIfNeeded(workingBitmap, 480)
            out.reset()
            smaller.compress(Bitmap.CompressFormat.JPEG, 52, out)
            if (smaller !== workingBitmap && smaller !== bitmap) smaller.recycle()
        }
        return out.toByteArray()
    }
}
