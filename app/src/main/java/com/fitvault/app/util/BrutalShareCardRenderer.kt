package com.fitvault.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.HairstyleCheckEntity
import com.fitvault.app.data.local.db.MirrorCheckEntity
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.domain.model.HairstyleSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object BrutalShareCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1440

    suspend fun shareOutfitCard(
        context: Context,
        shareDir: File,
        outfit: OutfitEntity,
        items: List<ClothingItemEntity>
    ) {
        val file = withContext(Dispatchers.IO) {
            renderOutfitPng(shareDir, outfit, items)
        }
        val siteHost = AppConfig.WEBSITE_BASE_URL
        sharePngFile(
            context,
            file,
            "Styled with Crinkle (${outfit.title}) — free offline wardrobe & outfit app: $siteHost"
        )
    }

    suspend fun shareMirrorCheckCard(
        context: Context,
        shareDir: File,
        check: MirrorCheckEntity
    ) {
        val file = withContext(Dispatchers.IO) {
            renderMirrorPng(shareDir, check)
        }
        sharePngFile(context, file, "Crinkle Mirror Check: ${check.overallScore}/10")
    }

    suspend fun shareHairstyleCard(
        context: Context,
        shareDir: File,
        check: HairstyleCheckEntity,
        suggestions: List<HairstyleSuggestion>
    ) {
        val file = withContext(Dispatchers.IO) {
            renderHairstylePng(shareDir, check, suggestions)
        }
        sharePngFile(context, file, "Crinkle Style Note: ${check.faceShape} (${check.currentHaircutScore}/10)")
    }

    private fun sharePngFile(context: Context, file: File, text: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Crinkle Lookbook").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun renderOutfitPng(
        shareDir: File,
        outfit: OutfitEntity,
        items: List<ClothingItemEntity>
    ): File {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawBaseCanvas(canvas, "CRINKLE  •  EDIT", outfit.occasion.uppercase(), Color.parseColor("#EDE2CE"))

        drawBrutalText(canvas, "TODAY'S EDIT.", 56f, 178f, WIDTH - 112, 54f, bold = true, color = Color.parseColor("#181512"))

        val tryOnFile = outfit.tryOnImagePath?.let { File(it) }?.takeIf { it.exists() }
        if (tryOnFile != null) {
            drawBrutalCard(canvas, 56f, 265f, WIDTH - 56f, 920f, Color.WHITE, shadow = 0f)
            decodeScaledBitmap(tryOnFile, 900, 620)?.let { photo ->
                drawBitmapCenterCrop(canvas, photo, RectF(68f, 277f, WIDTH - 68f, 908f))
                photo.recycle()
            }
        } else {
            // Left vertical color-palette swatches
            val swatchItems = items.distinctBy { it.primaryColor }.take(4)
            var sy = 285f
            swatchItems.forEach { piece ->
                val swPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = runCatching { Color.parseColor(piece.colorHex) }.getOrElse { Color.DKGRAY }
                    style = Paint.Style.FILL
                }
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#181512")
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawCircle(104f, sy + 36f, 32f, swPaint)
                canvas.drawCircle(104f, sy + 36f, 32f, ringPaint)
                drawBrutalText(canvas, piece.primaryColor.uppercase().take(8), 54f, sy + 78f, 108, 18f, bold = true, color = Color.parseColor("#6B6257"))
                sy += 136f
            }

            // Right editorial magazine spread card
            drawBrutalCard(canvas, 180f, 265f, WIDTH - 56f, 920f, Color.WHITE, shadow = 0f)
            val topPiece = items.firstOrNull { it.category in listOf("TOP", "ETHNIC", "FULL_BODY", "OUTERWEAR") } ?: items.firstOrNull()
            val bottomPiece = items.firstOrNull { it.category == "BOTTOM" && it != topPiece } ?: items.getOrNull(1)
            val footPiece = items.firstOrNull { it.category == "FOOTWEAR" && it != topPiece && it != bottomPiece } ?: items.getOrNull(2)

            fun drawSpreadTile(piece: ClothingItemEntity?, l: Float, t: Float, r: Float, b: Float) {
                if (piece == null) return
                drawBrutalCard(canvas, l, t, r, b, Color.parseColor("#FCFBF8"), shadow = 0f)
                val path = listOf(piece.cutoutImagePath, piece.originalImagePath).firstOrNull { File(it).exists() }
                if (path != null) {
                    decodeScaledBitmap(File(path), (r - l).toInt(), (b - t).toInt())?.let { itemBmp ->
                        drawBitmapFit(canvas, itemBmp, RectF(l + 14f, t + 14f, r - 14f, b - 14f))
                        itemBmp.recycle()
                    }
                }
            }
            drawSpreadTile(topPiece, 204f, 289f, 640f, 660f)
            drawSpreadTile(footPiece, 666f, 289f, WIDTH - 80f, 560f)
            drawSpreadTile(bottomPiece, 430f, 530f, WIDTH - 80f, 896f)
        }

        drawBrutalCard(canvas, 56f, 950f, WIDTH - 56f, 1280f, Color.parseColor("#EDE2CE"), shadow = 0f)
        val piecesLine = items.joinToString("  ·  ") { it.name.uppercase() }
        drawBrutalText(canvas, piecesLine, 80f, 978f, WIDTH - 160, 25f, bold = true, color = Color.parseColor("#181512"))
        drawBrutalText(canvas, outfit.bodyAndSkinMatchReason, 80f, 1085f, WIDTH - 160, 24f, bold = false, color = Color.parseColor("#544D44"))

        drawFooter(canvas)
        return writeTempSharePng(shareDir, bmp, "fit_${outfit.id}")
    }

    private fun renderMirrorPng(shareDir: File, check: MirrorCheckEntity): File {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawBaseCanvas(canvas, "MIRROR CHECK", "FIT ${check.overallScore}/10", Color.parseColor("#FF5C8D"))

        drawBrutalCard(canvas, 56f, 190f, WIDTH - 56f, 810f, Color.WHITE)
        val photoFile = File(check.imagePath)
        if (photoFile.exists()) {
            decodeScaledBitmap(photoFile, 900, 600)?.let { photo ->
                drawBitmapCenterCrop(canvas, photo, RectF(68f, 202f, WIDTH - 68f, 798f))
                photo.recycle()
            }
        }

        drawBrutalCard(canvas, 56f, 840f, 520f, 960f, Color.parseColor("#C6FF00"))
        drawBrutalText(canvas, "FIT: ${check.overallScore}/10", 86f, 875f, 380, 42f, bold = true)
        drawBrutalCard(canvas, 550f, 840f, WIDTH - 56f, 960f, Color.parseColor("#FFD600"))
        drawBrutalText(canvas, "COLOR: ${check.colorHarmonyScore}/10", 580f, 875f, 400, 42f, bold = true)

        drawBrutalCard(canvas, 56f, 990f, WIDTH - 56f, 1290f, Color.WHITE)
        drawBrutalText(canvas, check.summaryFeedback, 80f, 1015f, WIDTH - 160, 26f, bold = true)
        val tweaks = check.instantTweaks.take(2).joinToString("\n") { "→ $it" }
        drawBrutalText(canvas, tweaks, 80f, 1145f, WIDTH - 160, 24f, bold = false)

        drawFooter(canvas)
        return writeTempSharePng(shareDir, bmp, "mirror_${check.id}")
    }

    private fun renderHairstylePng(
        shareDir: File,
        check: HairstyleCheckEntity,
        suggestions: List<HairstyleSuggestion>
    ): File {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawBaseCanvas(canvas, "HAIRSTYLE DNA", "${check.faceShape.uppercase()} • ${check.currentHaircutScore}/10", Color.parseColor("#FFD600"))

        drawBrutalCard(canvas, 56f, 190f, WIDTH - 56f, 760f, Color.WHITE)
        val photoFile = File(check.imagePath)
        if (photoFile.exists()) {
            decodeScaledBitmap(photoFile, 900, 560)?.let { photo ->
                drawBitmapCenterCrop(canvas, photo, RectF(68f, 202f, WIDTH - 68f, 748f))
                photo.recycle()
            }
        }

        drawBrutalCard(canvas, 56f, 790f, WIDTH - 56f, 960f, Color.parseColor("#C4B5FD"))
        drawBrutalText(
            canvas,
            "FACE: ${check.faceShape.uppercase()} | SCORE: ${check.currentHaircutScore}/10\n${check.currentHaircutVerdict}",
            80f,
            814f,
            WIDTH - 160,
            26f,
            bold = true
        )

        drawBrutalCard(canvas, 56f, 990f, WIDTH - 56f, 1290f, Color.parseColor("#C6FF00"))
        val topPicks = suggestions.take(3).mapIndexed { i, s ->
            "${i + 1}. ${s.name} — ${s.dailyMaintenanceNote}"
        }.joinToString("\n\n")
        drawBrutalText(canvas, "TOP CUTS FOR YOU:\n$topPicks", 80f, 1014f, WIDTH - 160, 25f, bold = true)

        drawFooter(canvas)
        return writeTempSharePng(shareDir, bmp, "hair_${check.id}")
    }

    private fun drawBaseCanvas(canvas: Canvas, headerLeft: String, badgeRight: String, badgeColor: Int) {
        canvas.drawColor(Color.parseColor("#FAF7F2"))
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DAD1C3")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(18f, 18f, WIDTH - 18f, HEIGHT - 18f, borderPaint)

        drawBrutalText(canvas, headerLeft, 56f, 58f, 560, 52f, bold = true, color = Color.parseColor("#181512"))
        drawBrutalCard(canvas, 630f, 48f, WIDTH - 56f, 134f, badgeColor, shadow = 0f)
        drawBrutalText(canvas, badgeRight, 650f, 72f, 360, 28f, bold = true, color = Color.parseColor("#181512"))

        val linePaint = Paint().apply {
            color = Color.parseColor("#DAD1C3")
            strokeWidth = 3f
        }
        canvas.drawLine(18f, 155f, WIDTH - 18f, 155f, linePaint)
    }

    private fun drawFooter(canvas: Canvas) {
        drawBrutalCard(canvas, 56f, 1320f, WIDTH - 56f, 1396f, Color.parseColor("#181512"), shadow = 0f)
        val shortHost = AppConfig.WEBSITE_BASE_URL
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
        drawBrutalText(
            canvas,
            "STYLED OFFLINE WITH CRINKLE  •  $shortHost",
            78f,
            1344f,
            WIDTH - 156,
            21f,
            bold = true,
            color = Color.parseColor("#FAF7F2")
        )
    }

    private fun drawBrutalCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        fillColor: Int,
        shadow: Float = 12f
    ) {
        if (shadow > 0f) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(left + shadow, top + shadow, right + shadow, bottom + shadow, 16f, 16f, shadowPaint)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, fillPaint)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DAD1C3")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, strokePaint)
    }

    private fun drawBrutalText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Int,
        textSizePx: Float,
        bold: Boolean,
        color: Int = Color.BLACK
    ) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSizePx
            this.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(6)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun decodeScaledBitmap(file: File, reqW: Int, reqH: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > reqW * 2 || opts.outHeight / sample > reqH * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }

    private fun drawBitmapFit(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val scale = minOf(dst.width() / bmp.width, dst.height() / bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        val left = dst.left + (dst.width() - w) / 2f
        val top = dst.top + (dst.height() - h) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + w, top + h), null)
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val srcRatio = bmp.width.toFloat() / bmp.height.toFloat()
        val dstRatio = dst.width() / dst.height()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (bmp.height * dstRatio).toInt()
            val x = (bmp.width - cropW) / 2
            Rect(x, 0, x + cropW, bmp.height)
        } else {
            val cropH = (bmp.width / dstRatio).toInt()
            val y = (bmp.height - cropH) / 2
            Rect(0, y, bmp.width, y + cropH)
        }
        canvas.drawBitmap(bmp, srcRect, dst, null)
    }

    private fun writeTempSharePng(shareDir: File, bmp: Bitmap, prefix: String): File {
        shareDir.mkdirs()
        val outFile = File(shareDir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bmp.recycle()
        return outFile
    }
}
