package com.fitvault.app.data.local.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import com.fitvault.app.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ImageStorageManager(context: Context) {
    private val appContext = context.applicationContext

    val wardrobeDir: File by lazy { File(appContext.filesDir, "wardrobe").apply { mkdirs() } }
    val profileDir: File by lazy { File(appContext.filesDir, "profile").apply { mkdirs() } }
    val tryOnCacheDir: File by lazy { File(appContext.filesDir, "tryon_cache").apply { mkdirs() } }
    val mirrorChecksDir: File by lazy { File(appContext.filesDir, "mirror_checks").apply { mkdirs() } }
    val hairstylesDir: File by lazy { File(appContext.filesDir, "hairstyles").apply { mkdirs() } }
    val tempCameraDir: File by lazy { File(appContext.cacheDir, "camera_temp").apply { mkdirs() } }
    val shareCardsDir: File by lazy { File(appContext.cacheDir, "share_cards").apply { mkdirs() } }

    fun createTempCameraFile(): File {
        return File(tempCameraDir, "cam_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
    }

    suspend fun loadOrientedBitmapFromUri(uri: Uri, maxDimension: Int = 1600): Bitmap? =
        withContext(Dispatchers.IO) {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val orientation = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rotated = applyExifOrientation(decoded, orientation)
            downscaleBitmap(rotated, maxDimension)
        }

    suspend fun loadOrientedBitmapFromFile(file: File, maxDimension: Int = 1600): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@withContext null

            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val rotated = applyExifOrientation(decoded, orientation)
            downscaleBitmap(rotated, maxDimension)
        }

    suspend fun saveBitmapAsJpeg(bitmap: Bitmap, destFile: File, quality: Int = 90): String =
        withContext(Dispatchers.IO) {
            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { out ->
                val rgbBitmap = flattenTransparencyOnWhite(bitmap)
                rgbBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (rgbBitmap !== bitmap) rgbBitmap.recycle()
            }
            destFile.absolutePath
        }

    suspend fun saveBitmapAsPng(bitmap: Bitmap, destFile: File): String =
        withContext(Dispatchers.IO) {
            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            destFile.absolutePath
        }

    suspend fun saveBitmapAsWebp(
        bitmap: Bitmap,
        destFile: File,
        quality: Int = 80,
        maxDimension: Int = AppConfig.MAX_WARDROBE_CUTOUT_DIM
    ): String = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val scaled = downscaleBitmap(copy, maxDimension)
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        FileOutputStream(destFile).use { out ->
            scaled.compress(format, quality, out)
        }
        if (!scaled.isRecycled) scaled.recycle()
        destFile.absolutePath
    }

    suspend fun saveProfilePhotoFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bitmap = loadOrientedBitmapFromUri(uri, AppConfig.MAX_UPLOAD_IMAGE_DIMENSION) ?: return@withContext null
        val file = File(profileDir, "profile_${UUID.randomUUID()}.jpg")
        val saved = saveBitmapAsJpeg(bitmap, file, AppConfig.UPLOAD_JPEG_QUALITY)
        bitmap.recycle()
        saved
    }

    suspend fun saveMirrorPhotoFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bitmap = loadOrientedBitmapFromUri(uri, AppConfig.MAX_UPLOAD_IMAGE_DIMENSION) ?: return@withContext null
        val file = File(mirrorChecksDir, "mirror_${UUID.randomUUID()}.jpg")
        val saved = saveBitmapAsJpeg(bitmap, file, AppConfig.UPLOAD_JPEG_QUALITY)
        bitmap.recycle()
        saved
    }

    suspend fun saveHairstylePhotoFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bitmap = loadOrientedBitmapFromUri(uri, AppConfig.MAX_UPLOAD_IMAGE_DIMENSION) ?: return@withContext null
        val file = File(hairstylesDir, "hair_${UUID.randomUUID()}.jpg")
        val saved = saveBitmapAsJpeg(bitmap, file, AppConfig.UPLOAD_JPEG_QUALITY)
        bitmap.recycle()
        saved
    }

    suspend fun saveTryOnFromUri(uri: Uri, prefix: String): String? = withContext(Dispatchers.IO) {
        val bitmap = loadOrientedBitmapFromUri(uri, 1024) ?: return@withContext null
        val file = File(tryOnCacheDir, "tryon_${prefix}_${System.currentTimeMillis()}.jpg")
        val saved = saveBitmapAsJpeg(bitmap, file, 82)
        bitmap.recycle()
        saved
    }

    suspend fun copyFileAsHairstylePhoto(sourcePath: String): String? = withContext(Dispatchers.IO) {
        val bitmap = loadOrientedBitmapFromFile(File(sourcePath), AppConfig.MAX_UPLOAD_IMAGE_DIMENSION) ?: return@withContext null
        val file = File(hairstylesDir, "hair_${UUID.randomUUID()}.jpg")
        val saved = saveBitmapAsJpeg(bitmap, file, AppConfig.UPLOAD_JPEG_QUALITY)
        bitmap.recycle()
        saved
    }

    suspend fun saveTryOnBytes(bytes: ByteArray, outfitId: String): String = withContext(Dispatchers.IO) {
        val file = File(tryOnCacheDir, "tryon_${outfitId}_${System.currentTimeMillis()}.png")
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        file.absolutePath
    }

    suspend fun encodeImageFileForGeminiBase64(path: String): String? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists()) return@withContext null
        val bitmap = loadOrientedBitmapFromFile(file, AppConfig.MAX_UPLOAD_IMAGE_DIMENSION) ?: return@withContext null
        val flattened = flattenTransparencyOnWhite(bitmap)
        val baos = ByteArrayOutputStream()
        flattened.compress(Bitmap.CompressFormat.JPEG, AppConfig.UPLOAD_JPEG_QUALITY, baos)
        if (flattened !== bitmap) flattened.recycle()
        bitmap.recycle()
        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun rotateBitmapDegrees(bitmap: Bitmap, degrees: Float): Bitmap {
        val norm = ((degrees % 360f) + 360f) % 360f
        if (norm < 1f || norm > 359f) return bitmap
        val matrix = Matrix().apply { postRotate(norm) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun getStorageStats(): Pair<Long, Long> {
        val cacheBytes = dirSizeBytes(appContext.cacheDir) + dirSizeBytes(tryOnCacheDir)
        val mediaBytes = dirSizeBytes(wardrobeDir) +
            dirSizeBytes(profileDir) +
            dirSizeBytes(mirrorChecksDir) +
            dirSizeBytes(hairstylesDir)
        return cacheBytes to mediaBytes
    }

    suspend fun clearTransientCaches() = withContext(Dispatchers.IO) {
        appContext.cacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        appContext.codeCacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        tryOnCacheDir.listFiles()?.forEach { runCatching { it.delete() } }
        tempCameraDir.mkdirs()
        shareCardsDir.mkdirs()
    }

    suspend fun pruneStaleFilesAndOrphans(referencedPaths: Set<String>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val staleTempCutoff = now - 2L * 60L * 60L * 1000L // 2 hours
        tempCameraDir.listFiles()?.forEach { f ->
            if (f.lastModified() < staleTempCutoff) runCatching { f.delete() }
        }
        shareCardsDir.listFiles()?.forEach { f ->
            if (f.lastModified() < staleTempCutoff) runCatching { f.delete() }
        }

        // Keep at most newest 8 generated try-on previews that are not referenced elsewhere
        val tryOns = tryOnCacheDir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        tryOns.drop(8).forEach { f ->
            if (f.absolutePath !in referencedPaths) runCatching { f.delete() }
        }

        // Prune orphaned media files older than 10 minutes not referenced by any DB entry
        val orphanGraceCutoff = now - 10L * 60L * 1000L
        listOf(wardrobeDir, profileDir, mirrorChecksDir, hairstylesDir).forEach { dir ->
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < orphanGraceCutoff && f.absolutePath !in referencedPaths) {
                    runCatching { f.delete() }
                }
            }
        }
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun trimTransparentBounds(bitmap: Bitmap, paddingPx: Int = 12): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha > 16) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return bitmap
        val left = (minX - paddingPx).coerceAtLeast(0)
        val top = (minY - paddingPx).coerceAtLeast(0)
        val right = (maxX + paddingPx + 1).coerceAtMost(w)
        val bottom = (maxY + paddingPx + 1).coerceAtMost(h)
        return Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    }

    private fun flattenTransparencyOnWhite(src: Bitmap): Bitmap {
        if (!src.hasAlpha()) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun downscaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxCurrent = maxOf(bitmap.width, bitmap.height)
        if (maxCurrent <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / maxCurrent.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMax: Int): Int {
        var inSampleSize = 1
        val maxCurrent = maxOf(width, height)
        while ((maxCurrent / inSampleSize) > reqMax * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }
}
