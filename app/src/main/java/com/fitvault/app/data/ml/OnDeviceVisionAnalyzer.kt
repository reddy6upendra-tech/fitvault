package com.fitvault.app.data.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.remote.gemini.ClothingScanResult
import com.fitvault.app.data.remote.gemini.ProfileAnalysisResult
import com.fitvault.app.domain.engine.LabColor
import com.fitvault.app.domain.engine.OnDeviceColorUtils
import com.fitvault.app.domain.engine.SkinEvaluationInput
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

class OnDeviceVisionAnalyzer(
    private val appContext: Context?,
    private val imageStorage: ImageStorageManager
) {
    private val mlLock = Any()

    private val faceLandmarker: FaceLandmarker? by lazy {
        val ctx = appContext ?: return@lazy null
        runCatching {
            val baseOpts = BaseOptions.builder()
                .setModelAssetPath(ASSET_FACE_LANDMARKER)
                .build()
            val opts = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOpts)
                .setRunningMode(RunningMode.IMAGE)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.45f)
                .setMinFacePresenceConfidence(0.45f)
                .build()
            FaceLandmarker.createFromOptions(ctx, opts)
        }.getOrNull()
    }

    private val selfieSegmenter: ImageSegmenter? by lazy {
        val ctx = appContext ?: return@lazy null
        runCatching {
            val baseOpts = BaseOptions.builder()
                .setModelAssetPath(ASSET_SELFIE_SEGMENTER)
                .build()
            val opts = ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(baseOpts)
                .setRunningMode(RunningMode.IMAGE)
                .setOutputCategoryMask(true)
                .setOutputConfidenceMasks(false)
                .build()
            ImageSegmenter.createFromOptions(ctx, opts)
        }.getOrNull()
    }

    private val fashionInterpreter: Interpreter? by lazy {
        val ctx = appContext ?: return@lazy null
        runCatching {
            val buffer = loadModelBuffer(ctx, ASSET_FASHION_MODEL)
            val opts = Interpreter.Options().apply {
                setNumThreads(4)
            }
            Interpreter(buffer, opts)
        }.getOrNull()
    }

    private val fallbackFaceDetector by lazy {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setMinFaceSize(0.08f)
            .build()
        FaceDetection.getClient(opts)
    }

    suspend fun analyzeUserProfilePhotos(
        imagePaths: List<String>,
        styleGender: String,
        targetAesthetics: List<String>,
        proportionHint: String? = null,
        ageGroup: String = "18–25",
        fitPreference: String = "Regular",
        dailyEnvironment: String = "Campus / Casual",
        climateZone: String = "Moderate / Mixed"
    ): ProfileAnalysisResult = withContext(Dispatchers.Default) {
        val skinLabs = mutableListOf<LabColor>()
        val hairLabs = mutableListOf<LabColor>()
        val faceShapes = mutableListOf<String>()

        for (path in imagePaths.take(3)) {
            val rawBitmap = imageStorage.loadOrientedBitmapFromFile(File(path), 768) ?: continue
            val bitmap = ensureArgb8888(rawBitmap)
            try {
                val mpLandmarks = detectMediaPipeFaceLandmarks(bitmap)
                val maskSampled = collectMaskSkinAndHairSamples(bitmap, skinLabs, hairLabs)

                if (mpLandmarks != null) {
                    detectFaceShapeFromLandmarks(mpLandmarks, bitmap.width, bitmap.height)
                        ?.let { faceShapes.add(it) }
                    if (!maskSampled || skinLabs.size < 20) {
                        collectLandmarkPatchSamples(bitmap, mpLandmarks, skinLabs)
                    }
                } else {
                    val mlFaces = runCatching {
                        fallbackFaceDetector.process(InputImage.fromBitmap(bitmap, 0)).await()
                    }.getOrDefault(emptyList())
                    val primaryFace = mlFaces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                    if (primaryFace != null) {
                        if (!maskSampled) {
                            collectFallbackFaceSkinAndHairSamples(bitmap, primaryFace, skinLabs, hairLabs)
                        }
                        detectFallbackFaceShape(primaryFace)?.let { faceShapes.add(it) }
                    } else if (!maskSampled) {
                        collectFallbackCenterSkinSamples(bitmap, skinLabs)
                    }
                }
            } finally {
                if (bitmap !== rawBitmap && !bitmap.isRecycled) bitmap.recycle()
                if (!rawBitmap.isRecycled) rawBitmap.recycle()
            }
        }

        OnDeviceColorUtils.classifySkinProfile(
            SkinEvaluationInput(
                skinLabs = skinLabs,
                hairLabs = hairLabs,
                styleGender = styleGender,
                targetAesthetics = targetAesthetics,
                proportionHint = proportionHint,
                faceShapes = faceShapes,
                ageGroup = ageGroup,
                fitPreference = fitPreference,
                dailyEnvironment = dailyEnvironment,
                climateZone = climateZone
            )
        )
    }

    suspend fun analyzeGarmentImage(
        cutoutPath: String,
        originalPath: String,
        categoryHint: String? = null
    ): ClothingScanResult = withContext(Dispatchers.Default) {
        val origAmbientBitmap = imageStorage.loadOrientedBitmapFromFile(File(originalPath), 320)
        val cutoutBitmap = imageStorage.loadOrientedBitmapFromFile(File(cutoutPath), 480)
            ?: imageStorage.loadOrientedBitmapFromFile(File(originalPath), 480)
            ?: run {
                origAmbientBitmap?.recycle()
                throw IllegalArgumentException("Could not load clothing image on device.")
            }

        val fgAnalysis = try {
            extractForegroundStats(cutoutBitmap, origAmbientBitmap)
        } finally {
            if (origAmbientBitmap !== cutoutBitmap && origAmbientBitmap?.isRecycled == false) {
                origAmbientBitmap.recycle()
            }
        }

        val neuralBitmap = if (cutoutBitmap.hasAlpha()) {
            val whiteCanvas = Bitmap.createBitmap(
                cutoutBitmap.width,
                cutoutBitmap.height,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(whiteCanvas)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(cutoutBitmap, 0f, 0f, null)
            whiteCanvas
        } else {
            ensureArgb8888(
                imageStorage.loadOrientedBitmapFromFile(File(originalPath), 560) ?: cutoutBitmap
            )
        }
        if (!cutoutBitmap.isRecycled) cutoutBitmap.recycle()

        val probs = try {
            runFashionNeuralTta(neuralBitmap)
        } finally {
            if (!neuralBitmap.isRecycled) neuralBitmap.recycle()
        }

        val hintClean = categoryHint?.trim()?.uppercase()?.takeIf { it.isNotBlank() && it != "AUTO" }
        val classification = if (probs != null) {
            classifyGarmentWithNeuralFusion(
                classProbs = probs,
                elongation = fgAnalysis.elongation,
                fillRatio = fgAnalysis.fillRatio,
                hasSplitLegs = fgAnalysis.hasSplitLegs,
                twoSideBySideBlobs = fgAnalysis.twoSideBySideBlobs,
                isCheckedPattern = fgAnalysis.pattern == "Checked",
                primaryIsNeutral = fgAnalysis.primary.isNeutral,
                categoryHint = hintClean
            )
        } else {
            classifyGarmentFromSignals(
                mlLabels = emptyList(),
                aspectRatio = fgAnalysis.aspectRatio,
                hasSplitLegs = fgAnalysis.hasSplitLegs,
                primaryIsNeutral = fgAnalysis.primary.isNeutral,
                categoryHint = hintClean,
                elongation = fgAnalysis.elongation,
                fillRatio = fgAnalysis.fillRatio,
                twoSideBySideBlobs = fgAnalysis.twoSideBySideBlobs
            )
        }

        val cleanPattern = if (
            fgAnalysis.pattern == "Checked" &&
            classification.subCategory in setOf("Denim Jeans", "Trousers", "Trousers / Jeans", "Shorts", "Dress", "Skirt") &&
            !fgAnalysis.strongCheckered
        ) {
            "Solid"
        } else {
            fgAnalysis.pattern
        }

        val patternTag = if (cleanPattern == "Solid") "" else "$cleanPattern "
        val displayName = "${fgAnalysis.primary.name} $patternTag${classification.subCategory}"
            .replace(Regex("\\s+"), " ")
            .trim()

        val tags = buildList {
            add(fgAnalysis.primary.name.lowercase())
            add(classification.subCategory.lowercase())
            add(classification.formality.lowercase().replace('_', ' '))
            if (cleanPattern != "Solid") add(cleanPattern.lowercase())
            if (fgAnalysis.primary.isNeutral) add("versatile neutral")
        }.distinct().take(5)

        ClothingScanResult(
            name = displayName,
            category = classification.category,
            subCategory = classification.subCategory,
            primaryColor = fgAnalysis.primary.name,
            secondaryColors = fgAnalysis.secondaryColors,
            colorHex = fgAnalysis.primary.hex,
            pattern = cleanPattern,
            fabricWeight = classification.fabricWeight,
            formality = classification.formality,
            fit = classification.fit,
            styleTags = tags
        )
    }

    /**
     * Uses the neural orientation head to predict the clockwise rotation (0/90/180/270)
     * needed to stand an uploaded garment straight upright.
     */
    fun predictUprightRotationDegrees(bitmap: Bitmap): Float? {
        val interpreter = fashionInterpreter ?: return null
        val oriIdxOut = findOutputIndexByLastDim(interpreter, 4) ?: return null
        val gIdxOut = findOutputIndexByLastDim(interpreter, FASHION_CLASSES.size)

        val whiteBmp = if (bitmap.hasAlpha()) {
            Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also { dst ->
                val c = Canvas(dst)
                c.drawColor(Color.WHITE)
                c.drawBitmap(bitmap, 0f, 0f, null)
            }
        } else bitmap

        val letterboxBmp = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888)
        val inputBuf = ByteBuffer.allocateDirect(4 * 224 * 224 * 3).apply { order(ByteOrder.nativeOrder()) }
        val pixels = IntArray(224 * 224)
        return try {
            val canvas = Canvas(letterboxBmp)
            canvas.drawColor(Color.WHITE)
            val rw = whiteBmp.width.coerceAtLeast(1)
            val rh = whiteBmp.height.coerceAtLeast(1)
            val scale = minOf(224f * 0.92f / rw, 224f * 0.92f / rh)
            val dw = (rw * scale).toInt().coerceAtLeast(8)
            val dh = (rh * scale).toInt().coerceAtLeast(8)
            val x0 = (224 - dw) / 2
            val y0 = (224 - dh) / 2
            canvas.drawBitmap(whiteBmp, null, Rect(x0, y0, x0 + dw, y0 + dh), Paint(Paint.FILTER_BITMAP_FLAG))

            letterboxBmp.getPixels(pixels, 0, 224, 0, 0, 224, 224)
            inputBuf.rewind()
            for (px in pixels) {
                inputBuf.putFloat(((px ushr 16) and 0xFF).toFloat())
                inputBuf.putFloat(((px ushr 8) and 0xFF).toFloat())
                inputBuf.putFloat((px and 0xFF).toFloat())
            }
            inputBuf.rewind()

            val oriOut = Array(1) { FloatArray(4) }
            val gOut = Array(1) { FloatArray(FASHION_CLASSES.size) }
            val outputs = HashMap<Int, Any>(2).apply {
                put(oriIdxOut, oriOut)
                if (gIdxOut != null && gIdxOut != oriIdxOut) {
                    put(gIdxOut, gOut)
                }
            }
            synchronized(mlLock) {
                interpreter.runForMultipleInputsOutputs(arrayOf<Any>(inputBuf), outputs)
            }
            val oriProbs = softmax(oriOut[0])
            val bestOri = oriProbs.indices.maxByOrNull { oriProbs[it] } ?: 0
            val conf = oriProbs[bestOri]

            val gProbs = if (gIdxOut != null) softmax(gOut[0]) else null
            val topClassName = gProbs?.indices?.maxByOrNull { gProbs[it] }?.let { FASHION_CLASSES[it] }
            // Footwear/accessories photographed overhead should stay 0° rather than spin 180° upside-down
            val skipUpsideDownFlip = topClassName in setOf(
                "Sandals", "CasualShoes", "Sneakers", "Watch", "Belt", "Sunglasses", "Cap"
            )
            if (skipUpsideDownFlip && bestOri == 2) return 0f
            val minConf = if (topClassName in setOf("Jeans", "Trousers", "Dress", "KurtaEthnic", "Skirt")) 0.46f else 0.54f
            if (conf >= minConf) ((360 - bestOri * 90) % 360).toFloat() else null
        } catch (_: Throwable) {
            null
        } finally {
            if (whiteBmp !== bitmap && !whiteBmp.isRecycled) whiteBmp.recycle()
            if (!letterboxBmp.isRecycled) letterboxBmp.recycle()
        }
    }

    private fun findOutputIndexByLastDim(interpreter: Interpreter, dim: Int): Int? {
        for (i in 0 until interpreter.outputTensorCount) {
            val shape = interpreter.getOutputTensor(i).shape()
            if (shape.isNotEmpty() && shape.last() == dim) return i
        }
        return null
    }

    private fun detectMediaPipeFaceLandmarks(bitmap: Bitmap): List<NormalizedLandmark>? {
        val landmarker = faceLandmarker ?: return null
        return runCatching {
            val mpImage = BitmapImageBuilder(bitmap).build()
            try {
                val res = synchronized(mlLock) { landmarker.detect(mpImage) }
                res.faceLandmarks().firstOrNull()
            } finally {
                mpImage.close()
            }
        }.getOrNull()
    }

    private fun detectFaceShapeFromLandmarks(
        landmarks: List<NormalizedLandmark>,
        width: Int,
        height: Int
    ): String? {
        if (landmarks.size <= 454 || width < 16 || height < 16) return null
        val top = landmarks[10]
        val chin = landmarks[152]
        val lCheek = landmarks[234]
        val rCheek = landmarks[454]
        val lTemple = landmarks[54]
        val rTemple = landmarks[284]
        val lJaw = landmarks[172]
        val rJaw = landmarks[397]

        return classifyMediaPipeFaceShape(
            topX = top.x() * width,
            topY = top.y() * height,
            chinX = chin.x() * width,
            chinY = chin.y() * height,
            lCheekX = lCheek.x() * width,
            lCheekY = lCheek.y() * height,
            rCheekX = rCheek.x() * width,
            rCheekY = rCheek.y() * height,
            lTempleX = lTemple.x() * width,
            lTempleY = lTemple.y() * height,
            rTempleX = rTemple.x() * width,
            rTempleY = rTemple.y() * height,
            lJawX = lJaw.x() * width,
            lJawY = lJaw.y() * height,
            rJawX = rJaw.x() * width,
            rJawY = rJaw.y() * height
        )
    }

    /**
     * Multi-class selfie segmentation labels:
     * 0=background, 1=hair, 2=body-skin, 3=face-skin, 4=clothes, 5=others.
     */
    private fun collectMaskSkinAndHairSamples(
        bitmap: Bitmap,
        skinOut: MutableList<LabColor>,
        hairOut: MutableList<LabColor>
    ): Boolean {
        val segmenter = selfieSegmenter ?: return false
        return runCatching {
            val mpImage = BitmapImageBuilder(bitmap).build()
            try {
                val result = synchronized(mlLock) { segmenter.segment(mpImage) }
                val maskImage = result.categoryMask().orElse(null) ?: return false
                try {
                    val mw = maskImage.width
                    val mh = maskImage.height
                    if (mw <= 0 || mh <= 0) return false
                    val maskBuf = ByteBufferExtractor.extract(maskImage)
                    maskBuf.rewind()
                    val total = mw * mh
                    if (maskBuf.remaining() < total) return false
                    val maskBytes = ByteArray(total)
                    maskBuf.get(maskBytes)

                    val step = maxOf(1, minOf(mw, mh) / 140)
                    var skinCount = 0
                    var my = 0
                    while (my < mh) {
                        val by = (my * bitmap.height / mh).coerceIn(0, bitmap.height - 1)
                        var mx = 0
                        while (mx < mw) {
                            val label = maskBytes[my * mw + mx].toInt() and 0xFF
                            if (label == 3 || label == 1) {
                                val bx = (mx * bitmap.width / mw).coerceIn(0, bitmap.width - 1)
                                val px = bitmap.getPixel(bx, by)
                                val r = (px ushr 16) and 0xFF
                                val g = (px ushr 8) and 0xFF
                                val b = px and 0xFF
                                val lab = OnDeviceColorUtils.rgbToLab(r, g, b)
                                if (label == 3) {
                                    if (lab.l in 18.0..92.0 && isLikelySkinPixel(r, g, b)) {
                                        skinOut.add(lab)
                                        skinCount++
                                    }
                                } else {
                                    // Filter studio highlight washouts from true hair chroma
                                    if (lab.l < 65.0) {
                                        hairOut.add(lab)
                                    }
                                }
                            }
                            mx += step
                        }
                        my += step
                    }
                    skinCount >= 18
                } finally {
                    maskImage.close()
                }
            } finally {
                mpImage.close()
            }
        }.getOrDefault(false)
    }

    private fun collectLandmarkPatchSamples(
        bitmap: Bitmap,
        landmarks: List<NormalizedLandmark>,
        skinOut: MutableList<LabColor>
    ) {
        val w = bitmap.width
        val h = bitmap.height
        val radius = (minOf(w, h) * 0.04f).toInt().coerceIn(4, 20)
        val cheekAndForeheadIndices = intArrayOf(50, 280, 151)
        for (idx in cheekAndForeheadIndices) {
            if (idx >= landmarks.size) continue
            val cx = (landmarks[idx].x() * w).toInt()
            val cy = (landmarks[idx].y() * h).toInt()
            sampleRectSkin(bitmap, Rect(cx - radius, cy - radius, cx + radius, cy + radius), skinOut)
        }
    }

    private fun runFashionNeuralTta(srcBitmap: Bitmap): FloatArray? {
        val interpreter = fashionInterpreter ?: return null
        val nClasses = FASHION_CLASSES.size
        val gIdxOut = findOutputIndexByLastDim(interpreter, nClasses) ?: 0
        val oriIdxOut = findOutputIndexByLastDim(interpreter, 4)

        val sumProbs = FloatArray(nClasses)
        val maxProbs = FloatArray(nClasses)
        val angles = floatArrayOf(0f, 90f, 180f, 270f)

        val inputBuf = ByteBuffer.allocateDirect(4 * 224 * 224 * 3).apply {
            order(ByteOrder.nativeOrder())
        }
        val pixels = IntArray(224 * 224)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val letterboxBmp = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(letterboxBmp)

        try {
            val gOutArray = Array(1) { FloatArray(nClasses) }
            val oriOutArray = Array(1) { FloatArray(4) }
            val outputsMap = HashMap<Int, Any>(2).apply {
                put(gIdxOut, gOutArray)
                if (oriIdxOut != null && oriIdxOut != gIdxOut) put(oriIdxOut, oriOutArray)
            }
            for (angle in angles) {
                val rotBmp = if (angle == 0f) {
                    srcBitmap
                } else {
                    val m = Matrix().apply { postRotate(angle) }
                    Bitmap.createBitmap(srcBitmap, 0, 0, srcBitmap.width, srcBitmap.height, m, true)
                }
                try {
                    canvas.drawColor(Color.WHITE)
                    val rw = rotBmp.width.coerceAtLeast(1)
                    val rh = rotBmp.height.coerceAtLeast(1)
                    val scale = minOf(224f * 0.92f / rw, 224f * 0.92f / rh)
                    val dw = (rw * scale).toInt().coerceAtLeast(8)
                    val dh = (rh * scale).toInt().coerceAtLeast(8)
                    val x0 = (224 - dw) / 2
                    val y0 = (224 - dh) / 2
                    canvas.drawBitmap(rotBmp, null, Rect(x0, y0, x0 + dw, y0 + dh), paint)

                    letterboxBmp.getPixels(pixels, 0, 224, 0, 0, 224, 224)
                    inputBuf.rewind()
                    for (px in pixels) {
                        inputBuf.putFloat(((px ushr 16) and 0xFF).toFloat())
                        inputBuf.putFloat(((px ushr 8) and 0xFF).toFloat())
                        inputBuf.putFloat((px and 0xFF).toFloat())
                    }
                    inputBuf.rewind()

                    synchronized(mlLock) {
                        if (outputsMap.size > 1) {
                            interpreter.runForMultipleInputsOutputs(arrayOf<Any>(inputBuf), outputsMap)
                        } else {
                            interpreter.run(inputBuf, gOutArray)
                        }
                    }
                    val probs = softmax(gOutArray[0])
                    val weight = if (angle == 0f) 1.35f else 0.88f
                    for (j in 0 until nClasses) {
                        sumProbs[j] += probs[j] * weight
                        if (probs[j] > maxProbs[j]) maxProbs[j] = probs[j]
                    }
                } finally {
                    if (rotBmp !== srcBitmap && !rotBmp.isRecycled) rotBmp.recycle()
                }
            }
        } finally {
            if (!letterboxBmp.isRecycled) letterboxBmp.recycle()
        }

        val blended = FloatArray(nClasses)
        val norm = 1.35f + 3f * 0.88f
        for (j in 0 until nClasses) {
            blended[j] = 0.65f * (sumProbs[j] / norm) + 0.35f * maxProbs[j]
        }
        return blended
    }

    private fun softmax(logits: FloatArray): FloatArray {
        var maxVal = Float.NEGATIVE_INFINITY
        for (v in logits) if (v > maxVal) maxVal = v
        val out = FloatArray(logits.size)
        var sum = 0.0
        for (i in logits.indices) {
            val e = exp((logits[i] - maxVal).toDouble())
            out[i] = e.toFloat()
            sum += e
        }
        val invSum = if (sum > 0.0) (1.0 / sum).toFloat() else 1f
        for (i in out.indices) out[i] *= invSum
        return out
    }

    private fun loadModelBuffer(context: Context, assetPath: String): ByteBuffer {
        return runCatching {
            context.assets.openFd(assetPath).use { afd ->
                FileInputStream(afd.fileDescriptor).use { fis ->
                    fis.channel.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength)
                }
            }
        }.getOrElse {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            ByteBuffer.allocateDirect(bytes.size).apply {
                order(ByteOrder.nativeOrder())
                put(bytes)
                rewind()
            }
        }
    }

    private fun ensureArgb8888(bmp: Bitmap): Bitmap {
        return if (bmp.config == Bitmap.Config.ARGB_8888) bmp
        else bmp.copy(Bitmap.Config.ARGB_8888, false)
    }

    private fun detectFallbackFaceShape(face: Face): String? {
        val contour = face.getContour(FaceContour.FACE)?.points
        if (contour != null && contour.size >= 16) {
            val topY = contour.minOf { it.y }
            val botY = contour.maxOf { it.y }
            val faceH = (botY - topY).coerceAtLeast(1f)

            fun widthAtBand(fracA: Float, fracB: Float): Float? {
                val ya = topY + faceH * fracA
                val yb = topY + faceH * fracB
                val pts = contour.filter { it.y in ya..yb }
                if (pts.size < 2) return null
                return (pts.maxOf { it.x } - pts.minOf { it.x }).coerceAtLeast(1f)
            }

            val foreheadW = widthAtBand(0.14f, 0.30f)
            val cheekW = widthAtBand(0.38f, 0.58f)
            val jawW = widthAtBand(0.70f, 0.88f)
            if (foreheadW != null && cheekW != null && jawW != null && cheekW > 10f) {
                return classifyFaceShapeFromMeasurements(
                    heightToCheekRatio = faceH / cheekW,
                    foreheadToCheekRatio = foreheadW / cheekW,
                    jawToCheekRatio = jawW / cheekW
                )
            }
        }
        val box = face.boundingBox
        if (box.width() > 20 && box.height() > 20) {
            val hRatio = box.height().toFloat() / box.width().toFloat()
            return when {
                hRatio >= 1.38f -> "Oblong"
                hRatio <= 1.12f -> "Round"
                else -> "Oval"
            }
        }
        return null
    }

    private fun collectFallbackFaceSkinAndHairSamples(
        bitmap: Bitmap,
        face: Face,
        skinOut: MutableList<LabColor>,
        hairOut: MutableList<LabColor>
    ) {
        val box = face.boundingBox
        val patchRadius = (box.width() * 0.08f).toInt().coerceIn(4, 24)

        face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position?.let {
            samplePatchIfSkin(bitmap, it, patchRadius, skinOut)
        }
        face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position?.let {
            samplePatchIfSkin(bitmap, it, patchRadius, skinOut)
        }

        val fhX = box.centerX()
        val fhY = box.top + (box.height() * 0.20f).toInt()
        sampleRectSkin(
            bitmap = bitmap,
            rect = Rect(fhX - patchRadius, fhY - patchRadius / 2, fhX + patchRadius, fhY + patchRadius / 2),
            skinOut = skinOut
        )

        val hairTop = (box.top - (box.height() * 0.14f).toInt()).coerceAtLeast(0)
        val hairBottom = (box.top + (box.height() * 0.05f).toInt()).coerceAtMost(bitmap.height - 1)
        val hairLeft = (box.centerX() - (box.width() * 0.25f).toInt()).coerceAtLeast(0)
        val hairRight = (box.centerX() + (box.width() * 0.25f).toInt()).coerceAtMost(bitmap.width - 1)
        if (hairRight > hairLeft && hairBottom > hairTop) {
            val stepX = maxOf(1, (hairRight - hairLeft) / 8)
            val stepY = maxOf(1, (hairBottom - hairTop) / 5)
            var y = hairTop
            while (y <= hairBottom) {
                var x = hairLeft
                while (x <= hairRight) {
                    val px = bitmap.getPixel(x, y)
                    val lab = OnDeviceColorUtils.rgbToLab(
                        (px ushr 16) and 0xFF,
                        (px ushr 8) and 0xFF,
                        px and 0xFF
                    )
                    if (lab.l < 48.0) hairOut.add(lab)
                    x += stepX
                }
                y += stepY
            }
        }
    }

    private fun samplePatchIfSkin(
        bitmap: Bitmap,
        center: PointF,
        radius: Int,
        skinOut: MutableList<LabColor>
    ) {
        val cx = center.x.toInt()
        val cy = center.y.toInt()
        sampleRectSkin(bitmap, Rect(cx - radius, cy - radius, cx + radius, cy + radius), skinOut)
    }

    private fun sampleRectSkin(
        bitmap: Bitmap,
        rect: Rect,
        skinOut: MutableList<LabColor>
    ) {
        val left = rect.left.coerceIn(0, bitmap.width - 1)
        val right = rect.right.coerceIn(0, bitmap.width - 1)
        val top = rect.top.coerceIn(0, bitmap.height - 1)
        val bottom = rect.bottom.coerceIn(0, bitmap.height - 1)
        if (right <= left || bottom <= top) return

        val stepX = maxOf(1, (right - left) / 6)
        val stepY = maxOf(1, (bottom - top) / 6)
        var y = top
        while (y <= bottom) {
            var x = left
            while (x <= right) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (isLikelySkinPixel(r, g, b)) {
                    skinOut.add(OnDeviceColorUtils.rgbToLab(r, g, b))
                }
                x += stepX
            }
            y += stepY
        }
    }

    private fun collectFallbackCenterSkinSamples(
        bitmap: Bitmap,
        skinOut: MutableList<LabColor>
    ) {
        val xStart = (bitmap.width * 0.25f).toInt()
        val xEnd = (bitmap.width * 0.75f).toInt()
        val yStart = (bitmap.height * 0.10f).toInt()
        val yEnd = (bitmap.height * 0.55f).toInt()
        val stepX = maxOf(1, (xEnd - xStart) / 24)
        val stepY = maxOf(1, (yEnd - yStart) / 24)
        var y = yStart
        while (y < yEnd) {
            var x = xStart
            while (x < xEnd) {
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                if (isLikelySkinPixel(r, g, b)) {
                    skinOut.add(OnDeviceColorUtils.rgbToLab(r, g, b))
                }
                x += stepX
            }
            y += stepY
        }
    }

    private fun isLikelySkinPixel(r: Int, g: Int, b: Int): Boolean {
        val cb = 128.0 - 0.168736 * r - 0.331264 * g + 0.5 * b
        val cr = 128.0 + 0.5 * r - 0.418688 * g - 0.081312 * b
        if (cb !in 77.0..129.0 || cr !in 131.0..175.0) return false
        val l = OnDeviceColorUtils.rgbToLab(r, g, b).l
        return l in 18.0..92.0
    }

    private data class ColorBucketAcc(
        var count: Int = 0,
        var sumR: Long = 0,
        var sumG: Long = 0,
        var sumB: Long = 0
    )

    private data class ForegroundStats(
        val primary: com.fitvault.app.domain.engine.NamedColorMatch,
        val secondaryColors: List<String>,
        val pattern: String,
        val aspectRatio: Float,
        val elongation: Float,
        val fillRatio: Float,
        val hasSplitLegs: Boolean,
        val twoSideBySideBlobs: Boolean,
        val strongCheckered: Boolean = false
    )

    private fun extractForegroundStats(
        bitmap: Bitmap,
        originalBitmap: Bitmap? = null
    ): ForegroundStats {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val buckets = HashMap<Int, ColorBucketAcc>(256)
        data class RawPx(val r: Int, val g: Int, val b: Int, val lum: Double)
        val rawPixels = ArrayList<RawPx>(4096)
        var bgR = 0L; var bgG = 0L; var bgB = 0L; var bgCnt = 0
        var bboxAllSamples = 0
        var minX = w
        var maxX = 0
        var minY = h
        var maxY = 0
        var lumSum = 0.0
        var lumSqSum = 0.0
        var hTransitions = 0
        var prevLumH = -1.0

        val hasAlpha = bitmap.hasAlpha()
        val centerMarginX = (w * 0.16f).toInt()
        val centerMarginY = (h * 0.12f).toInt()
        val step = maxOf(1, minOf(w, h) / 150)

        fun isOpaqueAt(pxX: Int, pxY: Int): Boolean {
            if (pxX !in 0 until w || pxY !in 0 until h) return false
            return ((pixels[pxY * w + pxX] ushr 24) and 0xFF) >= 170
        }

        // Sample neutral border background from original unsegmented room photo when cutout uses alpha
        if (originalBitmap != null) {
            val ow = originalBitmap.width
            val oh = originalBitmap.height
            val oStep = maxOf(1, minOf(ow, oh) / 60)
            val marginX = (ow * 0.14f).toInt()
            val marginY = (oh * 0.12f).toInt()
            var oy = 0
            while (oy < oh) {
                var ox = 0
                while (ox < ow) {
                    val onBorder = ox < marginX || ox >= ow - marginX || oy < marginY || oy >= oh - marginY
                    if (onBorder) {
                        val px = originalBitmap.getPixel(ox, oy)
                        val br = (px ushr 16) and 0xFF
                        val bg = (px ushr 8) and 0xFF
                        val bb = px and 0xFF
                        if (br > 155 && bg > 155 && bb > 155 && (maxOf(br, bg, bb) - minOf(br, bg, bb)) <= 38) {
                            bgR += br; bgG += bg; bgB += bb; bgCnt++
                        }
                    }
                    ox += oStep
                }
                oy += oStep
            }
        }

        var y = 0
        while (y < h) {
            prevLumH = -1.0
            var x = 0
            while (x < w) {
                val px = pixels[y * w + x]
                val a = (px ushr 24) and 0xFF
                val isForeground = if (hasAlpha) {
                    a >= 180
                } else {
                    x in centerMarginX until (w - centerMarginX) && y in centerMarginY until (h - centerMarginY)
                }
                if (isForeground) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y

                    val interiorOk = if (hasAlpha) {
                        val rOff = maxOf(4, minOf(w, h) / 42)
                        isOpaqueAt(x - rOff, y) && isOpaqueAt(x + rOff, y) &&
                            isOpaqueAt(x, y - rOff) && isOpaqueAt(x, y + rOff)
                    } else true

                    if (interiorOk) {
                        val r = (px ushr 16) and 0xFF
                        val g = (px ushr 8) and 0xFF
                        val b = px and 0xFF
                        val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                        rawPixels.add(RawPx(r, g, b, lum))
                        lumSum += lum
                        lumSqSum += lum * lum
                        if (prevLumH >= 0.0 && abs(lum - prevLumH) > 22.0) {
                            hTransitions++
                        }
                        prevLumH = lum
                    } else {
                        prevLumH = -1.0
                    }
                } else {
                    // Collect light neutral background samples to estimate subtle room-light white balance
                    val br = (px ushr 16) and 0xFF
                    val bg = (px ushr 8) and 0xFF
                    val bb = px and 0xFF
                    if (!hasAlpha && br > 170 && bg > 170 && bb > 170 && (maxOf(br, bg, bb) - minOf(br, bg, bb)) <= 36) {
                        bgR += br; bgG += bg; bgB += bb; bgCnt++
                    }
                    prevLumH = -1.0
                }
                x += step
            }
            y += step
        }

        if (rawPixels.isEmpty()) {
            val fallback = OnDeviceColorUtils.nearestFashionColor(120, 125, 134)
            return ForegroundStats(
                primary = fallback,
                secondaryColors = emptyList(),
                pattern = "Solid",
                aspectRatio = h.toFloat() / w.coerceAtLeast(1),
                elongation = maxOf(w, h).toFloat() / minOf(w, h).coerceAtLeast(1),
                fillRatio = 0.6f,
                hasSplitLegs = false,
                twoSideBySideBlobs = false
            )
        }

        // Apply capped ambient white-balance compensation when neutral room background was sampled
        val (gainR, gainG, gainB) = if (bgCnt >= 40) {
            val mR = bgR.toFloat() / bgCnt
            val mG = bgG.toFloat() / bgCnt
            val mB = bgB.toFloat() / bgCnt
            val gray = (mR + mG + mB) / 3f
            Triple(
                (gray / mR.coerceAtLeast(1f)).coerceIn(0.86f, 1.16f),
                (gray / mG.coerceAtLeast(1f)).coerceIn(0.86f, 1.16f),
                (gray / mB.coerceAtLeast(1f)).coerceIn(0.86f, 1.16f)
            )
        } else {
            Triple(1f, 1f, 1f)
        }

        // Trim bottom 10% darkest fold shadows & top 8% specular highlight glare before color bucketing
        val midtoneList = if (rawPixels.size >= 50) {
            val sortedLum = rawPixels.sortedBy { it.lum }
            val startIdx = (sortedLum.size * 0.10).toInt()
            val endIdx = (sortedLum.size * 0.92).toInt().coerceAtLeast(startIdx + 1)
            sortedLum.subList(startIdx, endIdx)
        } else {
            rawPixels
        }

        var totalSamples = 0
        for (px in midtoneList) {
            val cr = (px.r * gainR).toInt().coerceIn(0, 255)
            val cg = (px.g * gainG).toInt().coerceIn(0, 255)
            val cb = (px.b * gainB).toInt().coerceIn(0, 255)
            val key = ((cr shr 3) shl 10) or ((cg shr 3) shl 5) or (cb shr 3)
            val acc = buckets.getOrPut(key) { ColorBucketAcc() }
            acc.count++
            acc.sumR += cr
            acc.sumG += cg
            acc.sumB += cb
            totalSamples++
        }

        var vTransitions = 0
        var vSamples = 0
        var gx = minX
        while (gx <= maxX) {
            var prevLumV = -1.0
            var gy = minY
            while (gy <= maxY) {
                val px = pixels[gy * w + gx]
                val ok = if (hasAlpha) ((px ushr 24) and 0xFF) >= 180 else true
                if (ok) {
                    val lum = 0.2126 * ((px ushr 16) and 0xFF) + 0.7152 * ((px ushr 8) and 0xFF) + 0.0722 * (px and 0xFF)
                    if (prevLumV >= 0.0 && abs(lum - prevLumV) > 22.0) vTransitions++
                    prevLumV = lum
                    vSamples++
                } else {
                    prevLumV = -1.0
                }
                gy += step
            }
            gx += step
        }

        val ranked = buckets.values.sortedByDescending { it.count }
        val top = ranked.first()
        val topR = (top.sumR / top.count).toInt()
        val topG = (top.sumG / top.count).toInt()
        val topB = (top.sumB / top.count).toInt()
        // Smooth weighted mean over coherent top color neighborhood to avoid single-bucket fold noise
        var cohR = 0L; var cohG = 0L; var cohB = 0L; var cohCnt = 0L
        for (bkt in ranked.take(4)) {
            val br = (bkt.sumR / bkt.count).toInt()
            val bg = (bkt.sumG / bkt.count).toInt()
            val bb = (bkt.sumB / bkt.count).toInt()
            if (abs(br - topR) + abs(bg - topG) + abs(bb - topB) <= 45) {
                cohR += bkt.sumR; cohG += bkt.sumG; cohB += bkt.sumB; cohCnt += bkt.count
            }
        }
        val pR = ((if (cohCnt > 0) cohR / cohCnt else topR.toLong())).toInt()
        val pG = ((if (cohCnt > 0) cohG / cohCnt else topG.toLong())).toInt()
        val pB = ((if (cohCnt > 0) cohB / cohCnt else topB.toLong())).toInt()
        val primary = OnDeviceColorUtils.nearestFashionColor(pR, pG, pB)
        val primaryLab = OnDeviceColorUtils.rgbToLab(pR, pG, pB)

        val secondaryColors = mutableListOf<String>()
        for (bucket in ranked.drop(1)) {
            val fraction = bucket.count.toFloat() / totalSamples.coerceAtLeast(1).toFloat()
            if (fraction < 0.07f || secondaryColors.size >= 2) break
            val sr = (bucket.sumR / bucket.count).toInt()
            val sg = (bucket.sumG / bucket.count).toInt()
            val sb = (bucket.sumB / bucket.count).toInt()
            val sLab = OnDeviceColorUtils.rgbToLab(sr, sg, sb)
            if (OnDeviceColorUtils.labDistance(primaryLab, sLab) >= 15.0) {
                val match = OnDeviceColorUtils.nearestFashionColor(sr, sg, sb)
                if (match.name != primary.name && !secondaryColors.contains(match.name)) {
                    secondaryColors.add(match.name)
                }
            }
        }

        val lumCount = rawPixels.size.coerceAtLeast(1)
        val meanLum = lumSum / lumCount
        val lumVariance = ((lumSqSum / lumCount) - (meanLum * meanLum)).coerceAtLeast(0.0)
        val hRate = hTransitions.toFloat() / lumCount.toFloat()
        val vRate = if (vSamples > 0) vTransitions.toFloat() / vSamples.toFloat() else 0f

        // Smooth lit-surface boost: if garment reads near bright neutral shadow (L 68..73) with low variance,
        // verify 75th-percentile lit pixel so white room-lit cotton isn't compressed into Light Grey.
        val resolvedPrimary = run {
            val basePrimary = primary
            val baseLab = primaryLab
            val baseSpread = maxOf(pR, pG, pB) - minOf(pR, pG, pB)
            if (basePrimary.name in setOf("Light Grey", "Grey") && baseLab.l in 66.0..73.5 && baseSpread <= 14 && midtoneList.size >= 40) {
                val p75Px = midtoneList[(midtoneList.size * 0.78).toInt().coerceAtMost(midtoneList.size - 1)]
                val lr = (p75Px.r * gainR).toInt().coerceIn(0, 255)
                val lg = (p75Px.g * gainG).toInt().coerceIn(0, 255)
                val lb = (p75Px.b * gainB).toInt().coerceIn(0, 255)
                val litMatch = OnDeviceColorUtils.nearestFashionColor(lr, lg, lb)
                if (litMatch.name == "White" || litMatch.name == "Off-White") litMatch else basePrimary
            } else basePrimary
        }

        val pattern = when {
            hRate >= 0.115f && vRate >= 0.115f && (lumVariance >= 1150.0 || (secondaryColors.isNotEmpty() && hRate >= 0.145f && vRate >= 0.145f)) -> "Checked"
            maxOf(hRate, vRate) >= 0.115f && (lumVariance >= 1150.0 || (secondaryColors.isNotEmpty() && maxOf(hRate, vRate) >= 0.145f)) -> "Striped"
            secondaryColors.size >= 2 && hRate > 0.16f -> "Printed"
            lumVariance > 1850.0 && secondaryColors.isNotEmpty() -> "Colorblock"
            else -> "Solid"
        }
        val strongCheckered = hRate >= 0.135f && vRate >= 0.135f && lumVariance > 1400.0

        val fgW = (maxX - minX).coerceAtLeast(1).toFloat()
        val fgH = (maxY - minY).coerceAtLeast(1).toFloat()
        val aspectRatio = fgH / fgW
        val elongation = maxOf(fgW / fgH, fgH / fgW)

        var bboxOpaque = 0
        for (sy in minY..maxY step maxOf(1, (fgH / 50).toInt())) {
            for (sx in minX..maxX step maxOf(1, (fgW / 50).toInt())) {
                bboxAllSamples++
                if (!hasAlpha || ((pixels[sy * w + sx] ushr 24) and 0xFF) >= 170) bboxOpaque++
            }
        }
        val fillRatio = if (bboxAllSamples > 0) bboxOpaque.toFloat() / bboxAllSamples else 0.65f

        var hasSplitLegs = false
        var twoSideBySideBlobs = false
        if (hasAlpha && fgH >= 32f && fgW >= 32f) {
            fun verticalBandRatios(yFracA: Float, yFracB: Float): Pair<Float, Float> {
                val ys = (minY + fgH * yFracA).toInt().coerceIn(0, h - 1)
                val ye = (minY + fgH * yFracB).toInt().coerceIn(ys, h - 1)
                val midA = (minX + fgW * 0.43f).toInt().coerceIn(0, w - 1)
                val midB = (minX + fgW * 0.57f).toInt().coerceIn(midA, w - 1)
                val lA = (minX + fgW * 0.14f).toInt().coerceIn(0, w - 1)
                val lB = (minX + fgW * 0.36f).toInt().coerceIn(lA, w - 1)
                val rA = (minX + fgW * 0.64f).toInt().coerceIn(0, w - 1)
                val rB = (minX + fgW * 0.86f).toInt().coerceIn(rA, w - 1)
                var midTot = 0; var midOp = 0
                var legTot = 0; var legOp = 0
                for (sy in ys..ye step 2) {
                    for (sx in midA..midB step 2) { midTot++; if (isOpaqueAt(sx, sy)) midOp++ }
                    for (sx in lA..lB step 2) { legTot++; if (isOpaqueAt(sx, sy)) legOp++ }
                    for (sx in rA..rB step 2) { legTot++; if (isOpaqueAt(sx, sy)) legOp++ }
                }
                val mr = if (midTot > 0) midOp.toFloat() / midTot else 1f
                val lr = if (legTot > 0) legOp.toFloat() / legTot else 0f
                return mr to lr
            }

            fun horizontalBandRatios(xFracA: Float, xFracB: Float): Pair<Float, Float> {
                val xs = (minX + fgW * xFracA).toInt().coerceIn(0, w - 1)
                val xe = (minX + fgW * xFracB).toInt().coerceIn(xs, w - 1)
                val midA = (minY + fgH * 0.43f).toInt().coerceIn(0, h - 1)
                val midB = (minY + fgH * 0.57f).toInt().coerceIn(midA, h - 1)
                val tA = (minY + fgH * 0.14f).toInt().coerceIn(0, h - 1)
                val tB = (minY + fgH * 0.36f).toInt().coerceIn(tA, h - 1)
                val bA = (minY + fgH * 0.64f).toInt().coerceIn(0, h - 1)
                val bB = (minY + fgH * 0.86f).toInt().coerceIn(bA, h - 1)
                var midTot = 0; var midOp = 0
                var legTot = 0; var legOp = 0
                for (sx in xs..xe step 2) {
                    for (sy in midA..midB step 2) { midTot++; if (isOpaqueAt(sx, sy)) midOp++ }
                    for (sy in tA..tB step 2) { legTot++; if (isOpaqueAt(sx, sy)) legOp++ }
                    for (sy in bA..bB step 2) { legTot++; if (isOpaqueAt(sx, sy)) legOp++ }
                }
                val mr = if (midTot > 0) midOp.toFloat() / midTot else 1f
                val lr = if (legTot > 0) legOp.toFloat() / legTot else 0f
                return mr to lr
            }

            val (topMid, topLeg) = verticalBandRatios(0.12f, 0.34f)
            val (botMid, botLeg) = verticalBandRatios(0.64f, 0.88f)
            val (leftMid, leftLeg) = horizontalBandRatios(0.12f, 0.36f)
            val (rightMid, rightLeg) = horizontalBandRatios(0.64f, 0.88f)

            val vertWaistTopPants = topMid >= 0.42f && botMid < 0.28f && botLeg > 0.32f
            val vertWaistBotPants = botMid >= 0.42f && topMid < 0.28f && topLeg > 0.32f
            val horizWaistLeftPants = leftMid >= 0.42f && rightMid < 0.28f && rightLeg > 0.32f
            val horizWaistRightPants = rightMid >= 0.42f && leftMid < 0.28f && leftLeg > 0.32f

            val bothEndsSplitVert = topMid < 0.24f && botMid < 0.24f && topLeg > 0.30f && botLeg > 0.30f
            val bothEndsSplitHoriz = leftMid < 0.24f && rightMid < 0.24f && leftLeg > 0.30f && rightLeg > 0.30f

            hasSplitLegs = vertWaistTopPants || vertWaistBotPants || horizWaistLeftPants || horizWaistRightPants
            twoSideBySideBlobs = !hasSplitLegs && (bothEndsSplitVert || bothEndsSplitHoriz)
        }

        return ForegroundStats(
            primary = resolvedPrimary,
            secondaryColors = secondaryColors,
            pattern = pattern,
            aspectRatio = aspectRatio,
            elongation = elongation,
            fillRatio = fillRatio,
            hasSplitLegs = hasSplitLegs,
            twoSideBySideBlobs = twoSideBySideBlobs,
            strongCheckered = strongCheckered
        )
    }

    companion object {
        private const val ASSET_FACE_LANDMARKER = "face_landmarker.task"
        private const val ASSET_SELFIE_SEGMENTER = "selfie_multiclass_256x256.tflite"
        private const val ASSET_FASHION_MODEL = "fitvault_fashion_v3_dyn.tflite"

        internal val FASHION_CLASSES = listOf(
            "TShirt", "PoloShirt", "CasualShirt", "Sweater",
            "Jeans", "Trousers", "Shorts", "Skirt",
            "Jacket", "Hoodie",
            "Sneakers", "CasualShoes", "Sandals",
            "Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie",
            "KurtaEthnic", "Dress"
        )

        private val CLASS_INDEX = FASHION_CLASSES.withIndex().associate { (i, c) -> c to i }

        internal fun classifyMediaPipeFaceShape(
            topX: Float, topY: Float,
            chinX: Float, chinY: Float,
            lCheekX: Float, lCheekY: Float,
            rCheekX: Float, rCheekY: Float,
            lTempleX: Float, lTempleY: Float,
            rTempleX: Float, rTempleY: Float,
            lJawX: Float, lJawY: Float,
            rJawX: Float, rJawY: Float
        ): String? {
            val cheekW = hypot(rCheekX - lCheekX, rCheekY - lCheekY)
            if (cheekW < 8f) return null
            // Landmark 10 sits just below upper hairline; 1.12 aligns full oval height cleanly.
            val faceH = hypot(chinX - topX, chinY - topY) * 1.12f
            val foreheadW = hypot(rTempleX - lTempleX, rTempleY - lTempleY)
            val jawW = hypot(rJawX - lJawX, rJawY - lJawY)
            return classifyFaceShapeFromMeasurements(
                heightToCheekRatio = faceH / cheekW,
                foreheadToCheekRatio = foreheadW / cheekW,
                jawToCheekRatio = jawW / cheekW
            )
        }

        internal fun classifyFaceShapeFromMeasurements(
            heightToCheekRatio: Float,
            foreheadToCheekRatio: Float,
            jawToCheekRatio: Float
        ): String {
            return when {
                heightToCheekRatio >= 1.46f -> "Oblong"
                foreheadToCheekRatio >= 0.90f && jawToCheekRatio <= 0.77f -> "Heart"
                jawToCheekRatio >= 0.90f && heightToCheekRatio <= 1.33f -> "Square"
                heightToCheekRatio <= 1.24f && jawToCheekRatio in 0.76f..0.90f -> "Round"
                else -> "Oval"
            }
        }

        internal data class GarmentClassification(
            val category: String,
            val subCategory: String,
            val fabricWeight: String,
            val formality: String,
            val fit: String
        )

        internal fun classifyGarmentWithNeuralFusion(
            classProbs: FloatArray,
            elongation: Float,
            fillRatio: Float,
            hasSplitLegs: Boolean,
            twoSideBySideBlobs: Boolean,
            isCheckedPattern: Boolean,
            primaryIsNeutral: Boolean,
            categoryHint: String?
        ): GarmentClassification {
            val p = classProbs.copyOf(FASHION_CLASSES.size)
            fun idx(name: String) = CLASS_INDEX[name] ?: 0
            fun prob(name: String) = p[idx(name)]

            // 1. Physical impossible masks: folded shirts or square bottoms cannot be skinny ties/belts
            if (elongation < 1.95f && fillRatio > 0.30f) {
                p[idx("Tie")] = 0f
                p[idx("Belt")] = 0f
            }

            // 2. Joined-waist split leg geometry confirms pants/jeans/shorts across any angle
            //    NEVER override clear footwear (two sandals/shoes whose heels or shadows touch)
            val rawFootwear = prob("Sandals") + prob("CasualShoes") + prob("Sneakers")
            if (hasSplitLegs && rawFootwear < 0.35f) {
                if (elongation < 1.24f && prob("Shorts") >= 0.08f && prob("Shorts") >= prob("Jeans") * 0.4f) {
                    p[idx("Shorts")] += 0.50f
                } else if (prob("Jeans") + prob("Trousers") + prob("Shorts") >= 0.14f) {
                    val jeansP = prob("Jeans")
                    val trouserP = prob("Trousers")
                    val denom = (jeansP + trouserP).coerceAtLeast(0.01f)
                    p[idx("Jeans")] += 0.65f * ((jeansP + 0.01f) / (denom + 0.02f))
                    p[idx("Trousers")] += 0.65f * ((trouserP + 0.01f) / (denom + 0.02f))
                }
            }

            // 3. Separate paired blobs boost footwear unless legs are joined at waist
            if (twoSideBySideBlobs && !hasSplitLegs) {
                p[idx("Sandals")] *= 1.35f
                p[idx("CasualShoes")] *= 1.35f
                p[idx("Sneakers")] *= 1.35f
            }

            // 4. Compact folded plaid/checkered top correction (only when not a split/denim bottom or crisp plaid skirt)
            val rawBottom = prob("Jeans") + prob("Trousers")
            val rawTop = prob("TShirt") + prob("PoloShirt") + prob("CasualShirt") + prob("Sweater")
            val rawSkirt = prob("Skirt")
            if (isCheckedPattern && !hasSplitLegs && !twoSideBySideBlobs && elongation < 1.38f && rawBottom < 0.35f && rawSkirt < 0.65f) {
                p[idx("Cap")] *= 0.20f
                p[idx("Skirt")] *= 0.35f
                p[idx("CasualShirt")] += 0.30f
            }

            // 5. Elongated denim stabilization
            if (elongation >= 1.24f && prob("Jeans") >= 0.36f && prob("CasualShirt") < 0.15f) {
                p[idx("Jeans")] += 0.15f
            }

            val updatedTop = prob("TShirt") + prob("PoloShirt") + prob("CasualShirt") + prob("Sweater")
            val kurtaScore = prob("KurtaEthnic")
            val topScore = updatedTop +
                if (elongation < 1.28f && kurtaScore < 0.65f) kurtaScore * 0.50f else 0f
            val suppressPlaidSkirt = isCheckedPattern && !hasSplitLegs && rawSkirt < 0.65f && updatedTop > 0.12f
            val bottomScore = prob("Jeans") + prob("Trousers") + prob("Shorts") +
                if (suppressPlaidSkirt) 0f else prob("Skirt")
            val outerScore = prob("Jacket") + prob("Hoodie")
            val footScore = prob("Sneakers") + prob("CasualShoes") + prob("Sandals")
            val accScore = prob("Watch") + prob("Belt") + prob("Sunglasses") + prob("Cap") + prob("Bag") + prob("Tie")
            val ethnicScore = if (elongation >= 1.28f || kurtaScore >= 0.65f) kurtaScore else kurtaScore * 0.45f
            val fullScore = prob("Dress")

            val categoryScores = mapOf(
                "TOP" to topScore,
                "BOTTOM" to bottomScore,
                "OUTERWEAR" to outerScore,
                "FOOTWEAR" to footScore,
                "ACCESSORY" to accScore,
                "ETHNIC" to ethnicScore,
                "FULL_BODY" to fullScore
            )
            val bestCat = categoryScores.maxByOrNull { it.value }?.key ?: "TOP"

            var detectedCat = bestCat
            var subCat: String
            var weight = "ALL_SEASON"
            var formality = "CASUAL"
            var fit = "Regular"

            when (bestCat) {
                "TOP" -> {
                    val topSub = listOf("TShirt", "PoloShirt", "CasualShirt", "Sweater").maxBy { prob(it) }
                    when (topSub) {
                        "PoloShirt" -> { subCat = "Polo Shirt"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL" }
                        "CasualShirt" -> { subCat = "Casual Shirt"; formality = "COLLEGE_DAILY" }
                        "Sweater" -> { subCat = "Sweater"; weight = "HEAVY_WINTER"; formality = "SMART_CASUAL" }
                        else -> { subCat = "T-Shirt"; weight = "LIGHT_SUMMER"; formality = "CASUAL" }
                    }
                }
                "BOTTOM" -> {
                    val botSub = if (suppressPlaidSkirt) {
                        listOf("Jeans", "Trousers", "Shorts").maxBy { prob(it) }
                    } else {
                        listOf("Jeans", "Trousers", "Shorts", "Skirt").maxBy { prob(it) }
                    }
                    when (botSub) {
                        "Jeans" -> { subCat = "Denim Jeans"; formality = "COLLEGE_DAILY" }
                        "Shorts" -> { subCat = "Shorts"; weight = "LIGHT_SUMMER"; formality = "CASUAL" }
                        "Skirt" -> { subCat = "Skirt"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL" }
                        else -> { subCat = "Trousers"; formality = "SMART_CASUAL" }
                    }
                }
                "OUTERWEAR" -> {
                    if (prob("Hoodie") > prob("Jacket")) {
                        subCat = "Hoodie"; weight = "HEAVY_WINTER"; formality = "CASUAL"; fit = "Relaxed"
                    } else {
                        subCat = "Jacket"; weight = "HEAVY_WINTER"; formality = "CASUAL"
                    }
                }
                "FOOTWEAR" -> {
                    val footSub = listOf("Sneakers", "CasualShoes", "Sandals").maxBy { prob(it) }
                    when (footSub) {
                        "Sandals" -> { subCat = "Sandals"; weight = "LIGHT_SUMMER"; formality = "CASUAL" }
                        "CasualShoes" -> {
                            subCat = if (primaryIsNeutral) "Casual Shoes" else "Sneakers"
                            formality = "SMART_CASUAL"
                        }
                        else -> { subCat = "Sneakers"; formality = "CASUAL" }
                    }
                }
                "ACCESSORY" -> {
                    val accSub = listOf("Watch", "Belt", "Sunglasses", "Cap", "Bag", "Tie").maxBy { prob(it) }
                    when (accSub) {
                        "Watch" -> { subCat = "Watch"; formality = "SMART_CASUAL" }
                        "Belt" -> { subCat = "Belt"; formality = "CASUAL" }
                        "Sunglasses" -> { subCat = "Sunglasses"; weight = "LIGHT_SUMMER"; formality = "CASUAL" }
                        "Cap" -> { subCat = "Cap"; formality = "CASUAL" }
                        "Bag" -> { subCat = "Bag"; formality = "CASUAL" }
                        else -> { subCat = "Tie"; formality = "FORMAL" }
                    }
                }
                "ETHNIC" -> {
                    subCat = "Kurta / Ethnic"; formality = "FESTIVE"
                }
                else -> {
                    subCat = "Dress"; formality = "SMART_CASUAL"
                }
            }

            if (categoryHint != null && categoryHint != detectedCat) {
                detectedCat = categoryHint
                subCat = overrideSubCategory(categoryHint, subCat)
            }

            return GarmentClassification(
                category = detectedCat,
                subCategory = subCat,
                fabricWeight = weight,
                formality = formality,
                fit = fit
            )
        }

        internal fun classifyGarmentFromSignals(
            mlLabels: List<Pair<String, Float>>,
            aspectRatio: Float,
            hasSplitLegs: Boolean,
            primaryIsNeutral: Boolean,
            categoryHint: String?,
            elongation: Float = maxOf(aspectRatio, 1f / aspectRatio.coerceAtLeast(0.1f)),
            fillRatio: Float = 0.65f,
            twoSideBySideBlobs: Boolean = false
        ): GarmentClassification {
            val labelText = mlLabels.joinToString(" | ") { it.first.lowercase() }

            fun containsAny(vararg words: String): Boolean = words.any { labelText.contains(it) }
            fun maxConf(vararg words: String): Float =
                mlLabels.filter { (lbl, _) ->
                    val lower = lbl.lowercase()
                    words.any { lower.contains(it) }
                }.maxOfOrNull { it.second } ?: 0f

            val topConf = maxConf("t-shirt", "tee", "polo", "jersey", "shirt", "collar", "dress shirt", "blouse", "top", "sweater", "knitwear", "pullover")
            val specificOuterConf = maxConf("blazer", "suit jacket", "tuxedo", "coat", "overcoat", "trench", "parka", "hoodie", "jacket", "cardigan", "bomber", "windbreaker")
            val footwearConf = maxConf("sneaker", "running shoe", "boot", "sandal", "flip-flop", "high heel", "dress shoe", "loafer", "shoe", "footwear")
            val bottomConf = maxConf("jeans", "denim", "trouser", "pant", "chino", "slacks", "shorts", "skirt")
            val tieBeltConf = maxConf("tie", "necktie", "belt")

            var detectedCat: String
            var subCat: String
            var weight = "ALL_SEASON"
            var formality = "CASUAL"
            var fit = "Regular"

            when {
                hasSplitLegs -> {
                    detectedCat = "BOTTOM"
                    when {
                        containsAny("jeans", "denim") -> {
                            subCat = "Denim Jeans"; formality = "COLLEGE_DAILY"
                        }
                        containsAny("shorts") && elongation < 1.30f && !containsAny("trouser", "pant", "chino", "slacks") -> {
                            subCat = "Shorts"; weight = "LIGHT_SUMMER"; formality = "CASUAL"
                        }
                        elongation < 1.24f && !containsAny("trouser", "pant", "chino", "jeans") -> {
                            subCat = "Shorts"; weight = "LIGHT_SUMMER"; formality = "CASUAL"
                        }
                        else -> {
                            subCat = "Trousers / Jeans"; formality = "SMART_CASUAL"
                        }
                    }
                }
                (footwearConf >= 0.62f && footwearConf >= topConf + 0.08f && footwearConf >= bottomConf) ||
                    (twoSideBySideBlobs && (footwearConf >= 0.45f || topConf < 0.50f)) -> {
                    detectedCat = "FOOTWEAR"
                    when {
                        containsAny("sneaker", "running shoe") -> {
                            subCat = "Sneakers"; formality = "CASUAL"
                        }
                        containsAny("boot") -> {
                            subCat = "Boots"; weight = "HEAVY_WINTER"; formality = "SMART_CASUAL"
                        }
                        containsAny("sandal", "flip-flop") -> {
                            subCat = "Sandals"; weight = "LIGHT_SUMMER"; formality = "CASUAL"
                        }
                        else -> {
                            subCat = if (primaryIsNeutral && !containsAny("sport", "athletic")) "Casual Shoes" else "Sneakers"
                            formality = "CASUAL"
                        }
                    }
                }
                containsAny("tie", "necktie") && (elongation >= 2.15f || fillRatio < 0.28f) && tieBeltConf >= 0.68f && topConf < 0.60f -> {
                    detectedCat = "ACCESSORY"; subCat = "Tie"; formality = "FORMAL"
                }
                containsAny("belt") && (elongation >= 2.20f || fillRatio < 0.28f) && tieBeltConf >= 0.65f -> {
                    detectedCat = "ACCESSORY"; subCat = "Belt"; formality = "CASUAL"
                }
                containsAny("watch") -> {
                    detectedCat = "ACCESSORY"; subCat = "Watch"; formality = "SMART_CASUAL"
                }
                containsAny("sunglasses", "glasses", "eyewear") -> {
                    detectedCat = "ACCESSORY"; subCat = "Sunglasses"; weight = "LIGHT_SUMMER"; formality = "CASUAL"
                }
                containsAny("hat", "cap", "beanie") -> {
                    detectedCat = "ACCESSORY"; subCat = "Cap"; formality = "CASUAL"
                }
                containsAny("bag", "backpack", "handbag", "purse") -> {
                    detectedCat = "ACCESSORY"; subCat = "Bag"; formality = "CASUAL"
                }
                containsAny("dress", "gown", "jumpsuit") -> {
                    detectedCat = "FULL_BODY"; subCat = "Dress"; formality = "SMART_CASUAL"
                }
                containsAny("sari", "kurta", "kimono", "traditional") -> {
                    detectedCat = "ETHNIC"; subCat = "Kurta / Ethnic"; formality = "FESTIVE"
                }
                containsAny("blazer", "suit jacket", "tuxedo") && specificOuterConf >= 0.68f -> {
                    detectedCat = "OUTERWEAR"; subCat = "Blazer"; formality = "FORMAL"
                }
                containsAny("coat", "overcoat", "trench", "parka") && specificOuterConf >= 0.68f -> {
                    detectedCat = "OUTERWEAR"; subCat = "Coat"; weight = "HEAVY_WINTER"; formality = "SMART_CASUAL"
                }
                containsAny("hoodie") && specificOuterConf >= 0.68f -> {
                    detectedCat = "OUTERWEAR"; subCat = "Hoodie"; weight = "HEAVY_WINTER"; formality = "CASUAL"; fit = "Relaxed"
                }
                containsAny("jacket", "cardigan", "bomber", "windbreaker") &&
                    specificOuterConf >= 0.76f && specificOuterConf > topConf + 0.12f -> {
                    detectedCat = "OUTERWEAR"; subCat = "Jacket"; weight = "HEAVY_WINTER"; formality = "CASUAL"
                }
                (elongation >= 1.24f) && containsAny("jeans", "denim") -> {
                    detectedCat = "BOTTOM"; subCat = "Denim Jeans"; formality = "COLLEGE_DAILY"
                }
                (elongation >= 1.20f) && containsAny("trouser", "pant", "chino", "slacks") -> {
                    detectedCat = "BOTTOM"; subCat = "Trousers"; formality = "SMART_CASUAL"
                }
                containsAny("skirt") -> {
                    detectedCat = "BOTTOM"; subCat = "Skirt"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"
                }
                containsAny("sweater", "knitwear", "pullover", "sweatshirt") -> {
                    detectedCat = "TOP"; subCat = "Sweater"; weight = "HEAVY_WINTER"; formality = "SMART_CASUAL"
                }
                containsAny("polo") -> {
                    detectedCat = "TOP"; subCat = "Polo Shirt"; weight = "LIGHT_SUMMER"; formality = "SMART_CASUAL"
                }
                containsAny("jersey", "activewear", "sportswear") -> {
                    detectedCat = "TOP"; subCat = "Athletic Tee"; weight = "LIGHT_SUMMER"; formality = "ATHLETIC"
                }
                containsAny("shirt", "collar", "dress shirt") -> {
                    detectedCat = "TOP"; subCat = "Casual Shirt"; formality = "COLLEGE_DAILY"
                }
                containsAny("t-shirt", "tee", "top", "blouse") -> {
                    detectedCat = "TOP"; subCat = "T-Shirt"; weight = "LIGHT_SUMMER"; formality = "CASUAL"
                }
                elongation >= 1.62f && !twoSideBySideBlobs && topConf < 0.55f -> {
                    detectedCat = "BOTTOM"; subCat = "Trousers / Jeans"; formality = "COLLEGE_DAILY"
                }
                containsAny("outerwear", "clothing", "plaid", "tartan", "sleeve") -> {
                    detectedCat = "TOP"; subCat = "Casual Shirt"; formality = "COLLEGE_DAILY"
                }
                else -> {
                    detectedCat = "TOP"; subCat = "Top / Shirt"; formality = "CASUAL"
                }
            }

            if (categoryHint != null && categoryHint != detectedCat) {
                detectedCat = categoryHint
                subCat = overrideSubCategory(categoryHint, subCat)
            }

            return GarmentClassification(
                category = detectedCat,
                subCategory = subCat,
                fabricWeight = weight,
                formality = formality,
                fit = fit
            )
        }

        private fun overrideSubCategory(categoryHint: String, defaultSub: String): String = when (categoryHint) {
            "TOP" -> "Shirt / Top"
            "BOTTOM" -> "Pants / Jeans"
            "OUTERWEAR" -> "Jacket / Layer"
            "FOOTWEAR" -> "Shoes / Sneakers"
            "ACCESSORY" -> "Accessory"
            "ETHNIC" -> "Ethnic Wear"
            "FULL_BODY" -> "Full Outfit"
            else -> defaultSub
        }
    }
}
