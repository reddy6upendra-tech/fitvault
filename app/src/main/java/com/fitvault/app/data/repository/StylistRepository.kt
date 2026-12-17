package com.fitvault.app.data.repository

import android.net.Uri
import com.fitvault.app.data.local.db.ClothingItemDao
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.CooldownRuleDao
import com.fitvault.app.data.local.db.OutfitDao
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.data.local.db.UserProfileDao
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.db.WearLogDao
import com.fitvault.app.data.local.db.WearLogEntity
import com.fitvault.app.data.local.db.WeatherCacheEntity
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.remote.weather.WeatherRepository
import com.fitvault.app.domain.engine.OfflineStylistEngine
import com.fitvault.app.domain.engine.WardrobeFilterEngine
import com.fitvault.app.util.DateUtils
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID

class StylistRepository(
    private val userProfileDao: UserProfileDao,
    private val clothingItemDao: ClothingItemDao,
    private val cooldownRuleDao: CooldownRuleDao,
    private val outfitDao: OutfitDao,
    private val wearLogDao: WearLogDao,
    private val weatherRepository: WeatherRepository,
    private val filterEngine: WardrobeFilterEngine,
    private val offlineStylistEngine: OfflineStylistEngine,
    private val imageStorage: ImageStorageManager
) {

    private val historyLock = Any()
    private val recentShownHistory = ArrayDeque<Set<String>>()

    fun observeOutfits(): Flow<List<OutfitEntity>> = outfitDao.observeAll()

    suspend fun getOutfitById(id: String): OutfitEntity? = outfitDao.getById(id)

    suspend fun generateOutfits(
        occasion: String,
        customPrompt: String?,
        includeCooldownItems: Boolean,
        outfitCount: Int = 3,
        clearPreviousUnpinned: Boolean = true,
        shuffleSeed: Long = System.nanoTime()
    ): List<OutfitEntity> {
        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val allItems = clothingItemDao.getAll()
        val rules = cooldownRuleDao.getAll()
        val today = DateUtils.todayEpochDay()
        val wearLogs = wearLogDao.getSince(today - 30L)
        val weather = weatherRepository.getFreshOrCachedWeather(forceRefresh = false)

        val filterResult = filterEngine.filterForOutfitGeneration(
            allItems = allItems,
            rules = rules,
            wearLogs = wearLogs,
            referenceTimeMillis = System.currentTimeMillis(),
            todayEpochDay = today,
            includeCooldownItems = includeCooldownItems
        )

        if (filterResult.cleanTotalCount < 2) {
            throw IllegalStateException("Add at least 2 CLEAN items in your Closet before generating outfits.")
        }
        if (filterResult.eligibleItems.size < 2) {
            throw IllegalStateException(
                "Most clean items are currently on cooldown. Enable \"Include cooldown items\" to style with them anyway."
            )
        }

        val recent14Combos = wearLogs
            .filter { it.dateEpochDay >= today - 14L && it.itemIds.isNotEmpty() }
            .map { it.itemIds.toSet() }
        val doNotRepeatSets = (recent14Combos + filterResult.recentExactComboSets).distinct()

        val liked = outfitDao.getLikedOutfits()
        val disliked = outfitDao.getDislikedOutfits()
        val historySnapshot = synchronized(historyLock) { recentShownHistory.toList() }
        val previouslyShown = (outfitDao.getUnpinned().map { it.itemIds.toSet() } + historySnapshot).distinct()

        val response = offlineStylistEngine.generateOutfits(
            profile = profile,
            eligibleItems = filterResult.eligibleItems,
            weather = weather,
            occasion = occasion,
            customPrompt = customPrompt?.trim()?.takeIf { it.isNotBlank() },
            recentExactComboSets = doNotRepeatSets,
            likedOutfits = liked,
            dislikedOutfits = disliked,
            outfitCount = outfitCount,
            previouslyShownComboSets = previouslyShown,
            shuffleSeed = shuffleSeed
        )

        val validIds = filterResult.eligibleItems.map { it.id }.toSet()
        val now = System.currentTimeMillis()
        val entities = response.outfits.mapNotNull { dto ->
            val cleanedIds = dto.itemIds.filter { validIds.contains(it) }.distinct()
            if (cleanedIds.isEmpty()) return@mapNotNull null
            if (filterEngine.isExactComboRecentlyWorn(cleanedIds, filterResult.recentExactComboSets)) {
                return@mapNotNull null
            }
            OutfitEntity(
                id = UUID.randomUUID().toString(),
                title = dto.title.ifBlank { "Curated Fit" },
                occasion = occasion,
                customPrompt = customPrompt?.trim()?.takeIf { it.isNotBlank() },
                itemIds = cleanedIds,
                stylingNotes = dto.stylingNotes,
                bodyAndSkinMatchReason = dto.bodyAndSkinMatchReason,
                weatherMatchNote = dto.weatherMatchNote.takeIf { it.isNotBlank() },
                createdAt = now
            )
        }

        val finalList = entities.ifEmpty {
            // Fallback in case every generated combo clashed with exact combo set on tiny closets
            response.outfits.mapNotNull { dto ->
                val cleanedIds = dto.itemIds.filter { validIds.contains(it) }.distinct()
                if (cleanedIds.isEmpty()) null else OutfitEntity(
                    id = UUID.randomUUID().toString(),
                    title = dto.title.ifBlank { "Curated Fit" },
                    occasion = occasion,
                    customPrompt = customPrompt?.trim()?.takeIf { it.isNotBlank() },
                    itemIds = cleanedIds,
                    stylingNotes = dto.stylingNotes,
                    bodyAndSkinMatchReason = dto.bodyAndSkinMatchReason,
                    weatherMatchNote = dto.weatherMatchNote.takeIf { it.isNotBlank() },
                    createdAt = now
                )
            }
        }

        if (finalList.isEmpty()) {
            throw IllegalStateException("Could not match a valid outfit from your available items. Try relaxing cooldowns or adding footwear/tops.")
        }

        if (clearPreviousUnpinned) {
            // Delete old unpinned FIT generations so only fresh generations + pinned looks appear
            val preservedTryOnPaths = wearLogDao.getSince(0L).mapNotNull { it.tryOnImagePath }.toSet()
            outfitDao.getUnpinned().forEach { oldOutfit ->
                val path = oldOutfit.tryOnImagePath
                if (!path.isNullOrBlank() && !preservedTryOnPaths.contains(path)) {
                    imageStorage.deleteFileQuietly(path)
                }
            }
            outfitDao.deleteUnpinned()
        }
        outfitDao.upsertAll(finalList)
        synchronized(historyLock) {
            finalList.forEach { entity ->
                val set = entity.itemIds.toSet()
                recentShownHistory.removeAll { it == set }
                recentShownHistory.addLast(set)
            }
            while (recentShownHistory.size > 12) {
                recentShownHistory.removeFirst()
            }
        }
        return finalList
    }

    suspend fun togglePinned(outfitId: String, currentPinned: Boolean) {
        outfitDao.updatePinned(outfitId, !currentPinned)
    }

    suspend fun swapOutfitItem(outfitId: String, oldItemId: String, newItemId: String) {
        val outfit = outfitDao.getById(outfitId) ?: return
        val updated = outfit.itemIds.map { if (it == oldItemId) newItemId else it }.distinct()
        val oldPath = outfit.tryOnImagePath
        if (!oldPath.isNullOrBlank()) {
            val isUsedInLogs = wearLogDao.getSince(0L).any { it.tryOnImagePath == oldPath }
            if (!isUsedInLogs) imageStorage.deleteFileQuietly(oldPath)
        }
        outfitDao.updateItemIdsAndClearTryOn(outfitId, updated)
    }

    suspend fun attachTryOnImageFromUri(outfitId: String, uri: Uri): String {
        val existing = outfitDao.getById(outfitId)
        val savedPath = imageStorage.saveTryOnFromUri(uri, outfitId)
            ?: throw IllegalArgumentException("Could not load selected image.")
        val oldPath = existing?.tryOnImagePath
        if (!oldPath.isNullOrBlank() && oldPath != savedPath) {
            val isUsedInLogs = wearLogDao.getSince(0L).any { it.tryOnImagePath == oldPath }
            if (!isUsedInLogs) imageStorage.deleteFileQuietly(oldPath)
        }
        outfitDao.updateTryOnPath(outfitId, savedPath)
        return savedPath
    }

    suspend fun generateVirtualTryOn(outfitId: String): String {
        val outfit = outfitDao.getById(outfitId)
            ?: throw IllegalArgumentException("Outfit not found.")
        val cached = outfit.tryOnImagePath
        if (!cached.isNullOrBlank() && File(cached).exists()) {
            return cached
        }
        throw IllegalStateException("Use the free Personal Gemini App / Web option in Try-On Me to generate your photo.")
    }

    suspend fun submitFeedback(outfitId: String, score: Int, note: String? = null) {
        outfitDao.updateFeedback(outfitId, score, note?.takeIf { it.isNotBlank() })
    }

    suspend fun wearOutfitToday(outfit: OutfitEntity, weather: WeatherCacheEntity?): WearLogEntity {
        val now = System.currentTimeMillis()
        val today = DateUtils.todayEpochDay()
        val weatherSummary = weather?.let {
            "${it.currentTempC.toInt()}°C ${it.conditionLabel} (${it.cityName})"
        }
        val log = WearLogEntity(
            id = UUID.randomUUID().toString(),
            dateEpochDay = today,
            outfitId = outfit.id,
            itemIds = outfit.itemIds,
            occasion = outfit.occasion,
            weatherSummary = weatherSummary,
            notes = outfit.title,
            tryOnImagePath = outfit.tryOnImagePath
        )
        wearLogDao.upsert(log)
        if (outfit.itemIds.isNotEmpty()) {
            clothingItemDao.markItemsWorn(outfit.itemIds, now)
        }
        return log
    }

    suspend fun deleteOutfit(outfitId: String) {
        val existing = outfitDao.getById(outfitId)
        val oldPath = existing?.tryOnImagePath
        if (!oldPath.isNullOrBlank()) {
            val isUsedInLogs = wearLogDao.getSince(0L).any { it.tryOnImagePath == oldPath }
            if (!isUsedInLogs) imageStorage.deleteFileQuietly(oldPath)
        }
        outfitDao.deleteById(outfitId)
    }
}
