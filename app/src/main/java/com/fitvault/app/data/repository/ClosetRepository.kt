package com.fitvault.app.data.repository

import android.net.Uri
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.ClothingItemDao
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.ml.OnDeviceVisionAnalyzer
import com.fitvault.app.data.ml.SubjectSegmentationHelper
import com.fitvault.app.domain.model.WardrobeIntakeProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class ClosetRepository(
    private val clothingItemDao: ClothingItemDao,
    private val segmentationHelper: SubjectSegmentationHelper,
    private val imageStorage: ImageStorageManager,
    private val visionAnalyzer: OnDeviceVisionAnalyzer
) {
    private val _intakeProgress = MutableStateFlow(WardrobeIntakeProgress())
    val intakeProgress: StateFlow<WardrobeIntakeProgress> = _intakeProgress.asStateFlow()

    fun observeAllItems(): Flow<List<ClothingItemEntity>> = clothingItemDao.observeAll()

    fun observeItem(id: String): Flow<ClothingItemEntity?> = clothingItemDao.observeById(id)

    suspend fun getAllItems(): List<ClothingItemEntity> = clothingItemDao.getAll()

    suspend fun intakePhotos(uris: List<Uri>, categoryHint: String? = null) {
        if (uris.isEmpty()) return
        val batch = uris.take(AppConfig.MAX_BULK_IMPORT_COUNT)
        val errors = mutableListOf<String>()
        val importedIds = mutableListOf<String>()
        _intakeProgress.value = WardrobeIntakeProgress(
            isRunning = true,
            totalCount = batch.size,
            completedCount = 0,
            currentLabel = "Starting closet scan..."
        )

        try {
            batch.forEachIndexed { index, uri ->
                val itemId = UUID.randomUUID().toString()
                _intakeProgress.value = WardrobeIntakeProgress(
                    isRunning = true,
                    totalCount = batch.size,
                    completedCount = index,
                    currentLabel = "Item ${index + 1}/${batch.size}: Removing background...",
                    errors = errors.toList()
                )

                val segmented = segmentationHelper.processWardrobeImage(uri, itemId)
                if (segmented == null) {
                    errors.add("Photo ${index + 1}: Could not read image.")
                    return@forEachIndexed
                }

                _intakeProgress.value = _intakeProgress.value.copy(
                    currentLabel = "Item ${index + 1}/${batch.size}: Smart-tagging garment..."
                )

                val scanResult = try {
                    visionAnalyzer.analyzeGarmentImage(
                        cutoutPath = segmented.cutoutPath,
                        originalPath = segmented.originalPath,
                        categoryHint = categoryHint
                    )
                } catch (e: Exception) {
                    errors.add("Item ${index + 1} smart-tag fallback (${e.message ?: "error"}); saved with defaults.")
                    null
                }

                val entity = if (scanResult != null) {
                    ClothingItemEntity(
                        id = itemId,
                        originalImagePath = segmented.originalPath,
                        cutoutImagePath = segmented.cutoutPath,
                        name = scanResult.name.ifBlank { "Wardrobe Piece" },
                        category = normalizeEnum(scanResult.category, AppConfig.CLOTHING_CATEGORIES, "TOP"),
                        subCategory = scanResult.subCategory.ifBlank { "Apparel" },
                        primaryColor = scanResult.primaryColor.ifBlank { "Neutral" },
                        secondaryColors = scanResult.secondaryColors,
                        colorHex = normalizeHex(scanResult.colorHex),
                        pattern = scanResult.pattern.ifBlank { "Solid" },
                        fabricWeight = normalizeEnum(scanResult.fabricWeight, AppConfig.FABRIC_WEIGHTS, "ALL_SEASON"),
                        formality = normalizeEnum(scanResult.formality, AppConfig.FORMALITIES, "CASUAL"),
                        fit = scanResult.fit.ifBlank { "Regular" },
                        styleTags = scanResult.styleTags,
                        availabilityStatus = "CLEAN"
                    )
                } else {
                    val fallbackCat = normalizeEnum(categoryHint.orEmpty(), AppConfig.CLOTHING_CATEGORIES, "TOP")
                    ClothingItemEntity(
                        id = itemId,
                        originalImagePath = segmented.originalPath,
                        cutoutImagePath = segmented.cutoutPath,
                        name = "New Garment (Tap to Edit)",
                        category = fallbackCat,
                        subCategory = "Casual",
                        primaryColor = "Unknown",
                        secondaryColors = emptyList(),
                        colorHex = "#6B7280",
                        pattern = "Solid",
                        fabricWeight = "ALL_SEASON",
                        formality = "CASUAL",
                        fit = "Regular",
                        styleTags = listOf("Needs Review"),
                        availabilityStatus = "CLEAN"
                    )
                }

                clothingItemDao.upsert(entity)
                importedIds.add(entity.id)
            }
        } finally {
            _intakeProgress.value = WardrobeIntakeProgress(
                isRunning = false,
                totalCount = batch.size,
                completedCount = batch.size,
                currentLabel = "",
                errors = errors.toList(),
                recentItemIds = importedIds.toList()
            )
        }
    }

    fun clearRecentIntakeIds() {
        _intakeProgress.value = _intakeProgress.value.copy(recentItemIds = emptyList())
    }

    suspend fun quickSetCategory(item: ClothingItemEntity, newCategory: String) {
        val normCat = normalizeEnum(newCategory, AppConfig.CLOTHING_CATEGORIES, item.category)
        if (normCat == item.category) return
        val newSub = when (normCat) {
            "TOP" -> "Shirt / Top"
            "BOTTOM" -> "Pants / Jeans"
            "OUTERWEAR" -> "Jacket / Layer"
            "FOOTWEAR" -> "Shoes / Sneakers"
            "ACCESSORY" -> "Accessory"
            "ETHNIC" -> "Ethnic Wear"
            "FULL_BODY" -> "Full Outfit"
            else -> item.subCategory
        }
        val refreshedName = item.name.ifBlank {
            val patPrefix = if (item.pattern.equals("Solid", ignoreCase = true) || item.pattern.isBlank()) "" else "${item.pattern} "
            "${item.primaryColor} $patPrefix$newSub".replace(Regex("\\s+"), " ").trim()
        }
        clothingItemDao.update(
            item.copy(
                category = normCat,
                subCategory = newSub,
                name = refreshedName
            )
        )
    }

    suspend fun updateItem(item: ClothingItemEntity) {
        clothingItemDao.update(item)
    }

    suspend fun upsertItems(items: List<ClothingItemEntity>) {
        if (items.isEmpty()) return
        clothingItemDao.upsertAll(items)
    }

    suspend fun reanalyzeItemWithAi(item: ClothingItemEntity): ClothingItemEntity {
        val cutout = listOf(item.cutoutImagePath, item.originalImagePath)
            .firstOrNull { java.io.File(it).exists() }
            ?: throw IllegalStateException("Garment image not found on device.")
        val orig = if (java.io.File(item.originalImagePath).exists()) item.originalImagePath else cutout
        val scanResult = visionAnalyzer.analyzeGarmentImage(cutoutPath = cutout, originalPath = orig)
        val updated = item.copy(
            name = scanResult.name.ifBlank { item.name },
            category = normalizeEnum(scanResult.category, AppConfig.CLOTHING_CATEGORIES, item.category),
            subCategory = scanResult.subCategory.ifBlank { item.subCategory },
            primaryColor = scanResult.primaryColor.ifBlank { item.primaryColor },
            secondaryColors = scanResult.secondaryColors,
            colorHex = normalizeHex(scanResult.colorHex),
            pattern = scanResult.pattern.ifBlank { item.pattern },
            fabricWeight = normalizeEnum(scanResult.fabricWeight, AppConfig.FABRIC_WEIGHTS, item.fabricWeight),
            formality = normalizeEnum(scanResult.formality, AppConfig.FORMALITIES, item.formality),
            fit = scanResult.fit.ifBlank { item.fit },
            styleTags = scanResult.styleTags
        )
        clothingItemDao.update(updated)
        return updated
    }

    suspend fun useOriginalAsCutout(item: ClothingItemEntity): ClothingItemEntity {
        val updated = item.copy(cutoutImagePath = item.originalImagePath)
        clothingItemDao.update(updated)
        return updated
    }

    suspend fun rotateItem90(item: ClothingItemEntity): ClothingItemEntity {
        val stamp = System.currentTimeMillis()
        val cutoutFile = java.io.File(item.cutoutImagePath)
        var nextCutoutPath = item.cutoutImagePath
        if (cutoutFile.exists()) {
            val bmp = imageStorage.loadOrientedBitmapFromFile(cutoutFile, AppConfig.MAX_WARDROBE_CUTOUT_DIM)
            if (bmp != null) {
                val rot = imageStorage.rotateBitmapDegrees(bmp, 90f)
                val dest = java.io.File(imageStorage.wardrobeDir, "${item.id}_cutout_$stamp.webp")
                nextCutoutPath = imageStorage.saveBitmapAsWebp(
                    bitmap = rot,
                    destFile = dest,
                    quality = 80,
                    maxDimension = AppConfig.MAX_WARDROBE_CUTOUT_DIM
                )
                if (rot !== bmp && !rot.isRecycled) rot.recycle()
                if (!bmp.isRecycled) bmp.recycle()
                if (cutoutFile.absolutePath != item.originalImagePath) {
                    imageStorage.deleteFileQuietly(cutoutFile.absolutePath)
                }
            }
        }

        val origFile = java.io.File(item.originalImagePath)
        var nextOrigPath = item.originalImagePath
        if (origFile.exists()) {
            val origBmp = imageStorage.loadOrientedBitmapFromFile(origFile, AppConfig.MAX_WARDROBE_ORIGINAL_DIM)
            if (origBmp != null) {
                val rotOrig = imageStorage.rotateBitmapDegrees(origBmp, 90f)
                val origDest = java.io.File(imageStorage.wardrobeDir, "${item.id}_orig_$stamp.jpg")
                nextOrigPath = imageStorage.saveBitmapAsJpeg(rotOrig, origDest, AppConfig.UPLOAD_JPEG_QUALITY)
                if (rotOrig !== origBmp && !rotOrig.isRecycled) rotOrig.recycle()
                if (!origBmp.isRecycled) origBmp.recycle()
                imageStorage.deleteFileQuietly(origFile.absolutePath)
            }
        }

        val updated = item.copy(
            originalImagePath = nextOrigPath,
            cutoutImagePath = nextCutoutPath
        )
        clothingItemDao.update(updated)
        return updated
    }

    suspend fun deleteItems(items: List<ClothingItemEntity>) {
        if (items.isEmpty()) return
        items.forEach { item ->
            imageStorage.deleteFileQuietly(item.originalImagePath)
            if (item.cutoutImagePath != item.originalImagePath) {
                imageStorage.deleteFileQuietly(item.cutoutImagePath)
            }
        }
        clothingItemDao.deleteByIds(items.map { it.id })
    }

    suspend fun toggleLaundryStatus(item: ClothingItemEntity) {
        val next = if (item.availabilityStatus == "CLEAN") "IN_LAUNDRY" else "CLEAN"
        clothingItemDao.updateAvailability(item.id, next)
    }

    suspend fun setAvailability(id: String, status: String) {
        clothingItemDao.updateAvailability(id, status)
    }

    suspend fun setAvailabilityForIds(ids: List<String>, status: String) {
        if (ids.isEmpty()) return
        clothingItemDao.updateAvailabilityForIds(ids, status)
    }

    suspend fun washAllLaundry() {
        clothingItemDao.washAllLaundry()
    }

    suspend fun deleteItem(item: ClothingItemEntity) {
        imageStorage.deleteFileQuietly(item.originalImagePath)
        if (item.cutoutImagePath != item.originalImagePath) {
            imageStorage.deleteFileQuietly(item.cutoutImagePath)
        }
        clothingItemDao.deleteById(item.id)
    }

    private fun normalizeEnum(raw: String, allowed: List<String>, fallback: String): String {
        val upper = raw.trim().uppercase().replace(' ', '_')
        return if (allowed.contains(upper)) upper else fallback
    }

    private fun normalizeHex(raw: String): String {
        val trimmed = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(trimmed)) trimmed.uppercase() else "#222222"
    }
}
