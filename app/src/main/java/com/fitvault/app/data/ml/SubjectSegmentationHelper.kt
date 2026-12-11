package com.fitvault.app.data.ml

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

data class SegmentedImageResult(
    val originalPath: String,
    val cutoutPath: String,
    val usedSegmentation: Boolean
)

class SubjectSegmentationHelper(
    private val storage: ImageStorageManager,
    private val orientationPredictor: ((Bitmap) -> Float?)? = null
) {
    private val segmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        SubjectSegmentation.getClient(options)
    }

    suspend fun processWardrobeImage(sourceUri: Uri, itemId: String): SegmentedImageResult? =
        withContext(Dispatchers.Default) {
            val orientedBitmap = storage.loadOrientedBitmapFromUri(
                sourceUri,
                AppConfig.MAX_WARDROBE_ORIGINAL_DIM
            ) ?: return@withContext null
            val origFile = File(storage.wardrobeDir, "${itemId}_orig.jpg")
            val cutoutFile = File(storage.wardrobeDir, "${itemId}_cutout.webp")

            val cutoutBitmap = runCatching {
                val inputImage = InputImage.fromBitmap(orientedBitmap, 0)
                val result = segmenter.process(inputImage).await()
                result.foregroundBitmap
            }.getOrNull()

            var usedSeg = false
            var uprightDeg = 0f
            val finalCutoutPath = if (cutoutBitmap != null && hasMeaningfulForeground(cutoutBitmap)) {
                val cleaned = isolatePrimaryGarmentComponents(cutoutBitmap)
                val trimmed = storage.trimTransparentBounds(cleaned, paddingPx = 12)
                uprightDeg = resolveHybridUprightDegrees(trimmed)
                val straightCutout = storage.rotateBitmapDegrees(trimmed, uprightDeg)
                val path = storage.saveBitmapAsWebp(
                    bitmap = straightCutout,
                    destFile = cutoutFile,
                    quality = 80,
                    maxDimension = AppConfig.MAX_WARDROBE_CUTOUT_DIM
                )
                if (straightCutout !== trimmed && !straightCutout.isRecycled) straightCutout.recycle()
                if (trimmed !== cleaned && !trimmed.isRecycled) trimmed.recycle()
                if (cleaned !== cutoutBitmap && !cleaned.isRecycled) cleaned.recycle()
                cutoutBitmap.recycle()
                usedSeg = true
                path
            } else {
                cutoutBitmap?.recycle()
                val fallback = centerCropMargin(orientedBitmap, 0.05f)
                uprightDeg = resolveHybridUprightDegrees(fallback)
                val straightFallback = storage.rotateBitmapDegrees(fallback, uprightDeg)
                val path = storage.saveBitmapAsWebp(
                    bitmap = straightFallback,
                    destFile = cutoutFile,
                    quality = 78,
                    maxDimension = AppConfig.MAX_WARDROBE_CUTOUT_DIM
                )
                if (straightFallback !== fallback && !straightFallback.isRecycled) straightFallback.recycle()
                if (fallback !== orientedBitmap && !fallback.isRecycled) fallback.recycle()
                path
            }

            val straightOrig = storage.rotateBitmapDegrees(orientedBitmap, uprightDeg)
            val origPath = storage.saveBitmapAsJpeg(straightOrig, origFile, AppConfig.UPLOAD_JPEG_QUALITY)
            if (straightOrig !== orientedBitmap && !straightOrig.isRecycled) straightOrig.recycle()
            orientedBitmap.recycle()
            SegmentedImageResult(
                originalPath = origPath,
                cutoutPath = finalCutoutPath,
                usedSegmentation = usedSeg
            )
        }

    private fun resolveHybridUprightDegrees(bitmap: Bitmap): Float {
        val neuralDeg = orientationPredictor?.invoke(bitmap)
        if (neuralDeg == null) {
            return computeUprightRotationDegrees(bitmap)
        }
        val candidate = if (neuralDeg == 0f) bitmap else storage.rotateBitmapDegrees(bitmap, neuralDeg)
        val sanityDeg = try {
            computeUprightRotationDegrees(candidate)
        } finally {
            if (candidate !== bitmap && !candidate.isRecycled) candidate.recycle()
        }
        return (neuralDeg + sanityDeg) % 360f
    }

    private fun hasMeaningfulForeground(bitmap: Bitmap): Boolean {
        val step = maxOf(1, minOf(bitmap.width, bitmap.height) / 40)
        var total = 0
        var opaque = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                total++
                val alpha = (bitmap.getPixel(x, y) ushr 24) and 0xFF
                if (alpha > 32) opaque++
                x += step
            }
            y += step
        }
        if (total == 0) return false
        val ratio = opaque.toFloat() / total.toFloat()
        return ratio in 0.025f..0.985f
    }

    private fun isolatePrimaryGarmentComponents(src: Bitmap): Bitmap {
        val gw = 96
        val gh = 96
        val w = src.width
        val h = src.height
        if (w < 16 || h < 16) return src

        val gridOpaque = BooleanArray(gw * gh)
        for (gy in 0 until gh) {
            val sy = ((gy + 0.5f) * h / gh).toInt().coerceIn(0, h - 1)
            for (gx in 0 until gw) {
                val sx = ((gx + 0.5f) * w / gw).toInt().coerceIn(0, w - 1)
                val a = (src.getPixel(sx, sy) ushr 24) and 0xFF
                gridOpaque[gy * gw + gx] = a >= 145
            }
        }

        val labels = IntArray(gw * gh)
        val areaByLabel = HashMap<Int, Int>()
        val centerScoreByLabel = HashMap<Int, Double>()
        val sumXByLabel = HashMap<Int, Long>()
        val sumYByLabel = HashMap<Int, Long>()
        var currentLabel = 0
        val queue = IntArray(gw * gh)

        for (i in 0 until gw * gh) {
            if (!gridOpaque[i] || labels[i] != 0) continue
            currentLabel++
            var head = 0
            var tail = 0
            queue[tail++] = i
            labels[i] = currentLabel
            var count = 0
            var centerWeighted = 0.0
            var sxSum = 0L
            var sySum = 0L

            while (head < tail) {
                val idx = queue[head++]
                val gx = idx % gw
                val gy = idx / gw
                count++
                sxSum += gx
                sySum += gy
                val inCenter = gx in (gw * 0.18).toInt()..(gw * 0.82).toInt() &&
                    gy in (gh * 0.18).toInt()..(gh * 0.82).toInt()
                centerWeighted += if (inCenter) 1.65 else 0.75

                if (gx > 0) {
                    val n = idx - 1
                    if (gridOpaque[n] && labels[n] == 0) { labels[n] = currentLabel; queue[tail++] = n }
                }
                if (gx + 1 < gw) {
                    val n = idx + 1
                    if (gridOpaque[n] && labels[n] == 0) { labels[n] = currentLabel; queue[tail++] = n }
                }
                if (gy > 0) {
                    val n = idx - gw
                    if (gridOpaque[n] && labels[n] == 0) { labels[n] = currentLabel; queue[tail++] = n }
                }
                if (gy + 1 < gh) {
                    val n = idx + gw
                    if (gridOpaque[n] && labels[n] == 0) { labels[n] = currentLabel; queue[tail++] = n }
                }
            }
            areaByLabel[currentLabel] = count
            centerScoreByLabel[currentLabel] = centerWeighted
            sumXByLabel[currentLabel] = sxSum
            sumYByLabel[currentLabel] = sySum
        }

        if (areaByLabel.isEmpty()) return src
        val primaryLabel = centerScoreByLabel.maxByOrNull { it.value }?.key ?: return src
        val primaryArea = areaByLabel[primaryLabel] ?: return src
        val primaryCx = (sumXByLabel[primaryLabel] ?: 0L).toFloat() / primaryArea
        val primaryCy = (sumYByLabel[primaryLabel] ?: 0L).toFloat() / primaryArea

        // Preserve a symmetric second shoe/sandal blob if roughly comparable size and near primary
        val keepLabels = HashSet<Int>().apply { add(primaryLabel) }
        for ((lbl, area) in areaByLabel) {
            if (lbl == primaryLabel) continue
            val cx = (sumXByLabel[lbl] ?: 0L).toFloat() / area.coerceAtLeast(1)
            val cy = (sumYByLabel[lbl] ?: 0L).toFloat() / area.coerceAtLeast(1)
            val distNorm = kotlin.math.hypot((cx - primaryCx).toDouble(), (cy - primaryCy).toDouble()) / gw.toDouble()
            if (area >= primaryArea * 0.28f && primaryArea < (gw * gh * 0.42f) && distNorm <= 0.55) {
                keepLabels.add(lbl)
            }
        }
        if (keepLabels.size == areaByLabel.size) return src

        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val gy = (y * gh / h).coerceIn(0, gh - 1)
            val rowOff = y * w
            val gridOff = gy * gw
            for (x in 0 until w) {
                val gx = (x * gw / w).coerceIn(0, gw - 1)
                val lbl = labels[gridOff + gx]
                if (lbl != 0 && lbl !in keepLabels) {
                    pixels[rowOff + x] = pixels[rowOff + x] and 0x00FFFFFF
                }
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun computeUprightRotationDegrees(bitmap: Bitmap): Float {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 24 || h < 24) return 0f
        val hasAlpha = bitmap.hasAlpha()
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var maxX = 0
        var minY = h
        var maxY = 0
        fun isOpaque(pxX: Int, pxY: Int): Boolean {
            if (pxX !in 0 until w || pxY !in 0 until h) return false
            val px = pixels[pxY * w + pxX]
            return if (hasAlpha) ((px ushr 24) and 0xFF) >= 165
            else (((px ushr 16) and 0xFF) < 238 || ((px ushr 8) and 0xFF) < 238 || (px and 0xFF) < 238)
        }

        val step = maxOf(1, minOf(w, h) / 100)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if (isOpaque(x, y)) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += step
            }
            y += step
        }
        val fgW = (maxX - minX).coerceAtLeast(1).toFloat()
        val fgH = (maxY - minY).coerceAtLeast(1).toFloat()
        if (fgW < 24f || fgH < 24f) return 0f

        fun vBand(yA: Float, yB: Float): Pair<Float, Float> {
            val ys = (minY + fgH * yA).toInt().coerceIn(0, h - 1)
            val ye = (minY + fgH * yB).toInt().coerceIn(ys, h - 1)
            val mA = (minX + fgW * 0.43f).toInt().coerceIn(0, w - 1)
            val mB = (minX + fgW * 0.57f).toInt().coerceIn(mA, w - 1)
            val lA = (minX + fgW * 0.14f).toInt().coerceIn(0, w - 1)
            val lB = (minX + fgW * 0.36f).toInt().coerceIn(lA, w - 1)
            val rA = (minX + fgW * 0.64f).toInt().coerceIn(0, w - 1)
            val rB = (minX + fgW * 0.86f).toInt().coerceIn(rA, w - 1)
            var mT = 0; var mO = 0; var lT = 0; var lO = 0
            for (sy in ys..ye step 2) {
                for (sx in mA..mB step 2) { mT++; if (isOpaque(sx, sy)) mO++ }
                for (sx in lA..lB step 2) { lT++; if (isOpaque(sx, sy)) lO++ }
                for (sx in rA..rB step 2) { lT++; if (isOpaque(sx, sy)) lO++ }
            }
            return (if (mT > 0) mO.toFloat() / mT else 1f) to (if (lT > 0) lO.toFloat() / lT else 0f)
        }

        fun hBand(xA: Float, xB: Float): Pair<Float, Float> {
            val xs = (minX + fgW * xA).toInt().coerceIn(0, w - 1)
            val xe = (minX + fgW * xB).toInt().coerceIn(xs, w - 1)
            val mA = (minY + fgH * 0.43f).toInt().coerceIn(0, h - 1)
            val mB = (minY + fgH * 0.57f).toInt().coerceIn(mA, h - 1)
            val tA = (minY + fgH * 0.14f).toInt().coerceIn(0, h - 1)
            val tB = (minY + fgH * 0.36f).toInt().coerceIn(tA, h - 1)
            val bA = (minY + fgH * 0.64f).toInt().coerceIn(0, h - 1)
            val bB = (minY + fgH * 0.86f).toInt().coerceIn(bA, h - 1)
            var mT = 0; var mO = 0; var lT = 0; var lO = 0
            for (sx in xs..xe step 2) {
                for (sy in mA..mB step 2) { mT++; if (isOpaque(sx, sy)) mO++ }
                for (sy in tA..tB step 2) { lT++; if (isOpaque(sx, sy)) lO++ }
                for (sy in bA..bB step 2) { lT++; if (isOpaque(sx, sy)) lO++ }
            }
            return (if (mT > 0) mO.toFloat() / mT else 1f) to (if (lT > 0) lO.toFloat() / lT else 0f)
        }

        val (topMid, topLeg) = vBand(0.12f, 0.34f)
        val (topEdgeMid, _) = vBand(0.04f, 0.22f)
        val (botMid, botLeg) = vBand(0.64f, 0.88f)
        val (botEdgeMid, _) = vBand(0.76f, 0.96f)
        val (leftMid, leftLeg) = hBand(0.12f, 0.36f)
        val (rightMid, rightLeg) = hBand(0.64f, 0.88f)

        val topWaistMid = maxOf(topMid, topEdgeMid)
        val botWaistMid = maxOf(botMid, botEdgeMid)

        val vertWaistTopPants = topWaistMid >= 0.36f && botMid < 0.25f && botLeg > 0.30f && topWaistMid >= botMid + 0.16f
        val vertWaistBotPants = botWaistMid >= 0.36f && topMid < 0.25f && topLeg > 0.30f && botWaistMid >= topMid + 0.16f
        val horizWaistLeftPants = leftMid >= 0.42f && rightMid < 0.26f && rightLeg > 0.32f
        val horizWaistRightPants = rightMid >= 0.42f && leftMid < 0.26f && leftLeg > 0.32f

        // Only rotate in fallback geometry when unambiguous waist-to-leg asymmetry exists
        return when {
            vertWaistTopPants -> 0f
            vertWaistBotPants -> 180f
            horizWaistLeftPants -> 90f
            horizWaistRightPants -> 270f
            else -> 0f
        }
    }

    private fun centerCropMargin(bitmap: Bitmap, marginFraction: Float): Bitmap {
        val dx = (bitmap.width * marginFraction).toInt()
        val dy = (bitmap.height * marginFraction).toInt()
        val w = (bitmap.width - 2 * dx).coerceAtLeast(1)
        val h = (bitmap.height - 2 * dy).coerceAtLeast(1)
        return Bitmap.createBitmap(bitmap, dx, dy, w, h)
    }
}
