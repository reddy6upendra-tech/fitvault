package com.fitvault.app.data.repository

import android.net.Uri
import com.fitvault.app.data.local.db.ClothingItemDao
import com.fitvault.app.data.local.db.HairstyleCheckDao
import com.fitvault.app.data.local.db.HairstyleCheckEntity
import com.fitvault.app.data.local.db.MirrorCheckDao
import com.fitvault.app.data.local.db.MirrorCheckEntity
import com.fitvault.app.data.local.db.PackingPlanDao
import com.fitvault.app.data.local.db.PackingPlanEntity
import com.fitvault.app.data.local.db.UserProfileDao
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.remote.gemini.GeminiClient
import com.fitvault.app.data.remote.weather.WeatherRepository
import com.fitvault.app.domain.model.HairstyleSuggestion
import com.fitvault.app.domain.model.TripBuySuggestion
import com.fitvault.app.domain.model.TripDayPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
private data class StudioProfilePayload(
    val skinUndertone: String,
    val skinDepthAndContrast: String,
    val bodyShapeAndProportions: String,
    val bestColors: List<String>,
    val colorsToAvoid: List<String>,
    val flatteringSilhouettes: List<String>
)

@Serializable
private data class StudioClosetItem(
    val id: String,
    val name: String,
    val category: String,
    val primaryColor: String,
    val fabricWeight: String,
    val formality: String,
    val fit: String
)

class StudioRepository(
    private val mirrorCheckDao: MirrorCheckDao,
    private val packingPlanDao: PackingPlanDao,
    private val hairstyleCheckDao: HairstyleCheckDao,
    private val clothingItemDao: ClothingItemDao,
    private val userProfileDao: UserProfileDao,
    private val weatherRepository: WeatherRepository,
    private val imageStorage: ImageStorageManager,
    private val geminiClient: GeminiClient
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observeMirrorChecks(): Flow<List<MirrorCheckEntity>> = mirrorCheckDao.observeAll()

    fun observePackingPlans(): Flow<List<PackingPlanEntity>> = packingPlanDao.observeAll()

    fun observeHairstyleChecks(): Flow<List<HairstyleCheckEntity>> = hairstyleCheckDao.observeAll()

    fun observeUserProfile(): Flow<UserProfileEntity?> = userProfileDao.observeProfile()

    suspend fun analyzeMirrorCheck(uri: Uri, occasion: String?): MirrorCheckEntity {
        val savedPath = imageStorage.saveMirrorPhotoFromUri(uri)
            ?: throw IllegalArgumentException("Could not save mirror photo.")
        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val profileJson = json.encodeToString(
            StudioProfilePayload(
                skinUndertone = profile.skinUndertone.ifBlank { "Neutral" },
                skinDepthAndContrast = profile.skinDepthAndContrast.ifBlank { "Medium" },
                bodyShapeAndProportions = profile.bodyShapeAndProportions.ifBlank { "Balanced" },
                bestColors = profile.bestColors,
                colorsToAvoid = profile.colorsToAvoid,
                flatteringSilhouettes = profile.flatteringSilhouettes
            )
        )

        val result = try {
            geminiClient.rateMirrorCheck(savedPath, occasion?.trim(), profileJson)
        } catch (e: Exception) {
            imageStorage.deleteFileQuietly(savedPath)
            throw e
        }

        val entity = MirrorCheckEntity(
            id = UUID.randomUUID().toString(),
            imagePath = savedPath,
            occasion = occasion?.trim()?.takeIf { it.isNotBlank() },
            overallScore = result.overallScore.coerceIn(1, 10),
            colorHarmonyScore = result.colorHarmonyScore.coerceIn(1, 10),
            proportionVerdict = result.proportionVerdict,
            whatsWorking = result.whatsWorking,
            instantTweaks = result.instantTweaks,
            summaryFeedback = result.summaryFeedback
        )
        mirrorCheckDao.upsert(entity)
        return entity
    }

    suspend fun deleteMirrorCheck(check: MirrorCheckEntity) {
        imageStorage.deleteFileQuietly(check.imagePath)
        mirrorCheckDao.deleteById(check.id)
    }

    suspend fun createTripPackingPlan(
        destination: String,
        days: Int,
        manualWeatherOverride: String?,
        occasions: List<String>
    ): PackingPlanEntity {
        val cleanDest = destination.trim().ifBlank { throw IllegalArgumentException("Enter a destination city.") }
        val safeDays = days.coerceIn(1, 14)
        val items = clothingItemDao.getAll().filter { it.availabilityStatus != "UNAVAILABLE" }
        if (items.size < 3) {
            throw IllegalStateException("Add at least 3 clothes to your Closet before generating a trip capsule.")
        }

        val weatherSummary = manualWeatherOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: weatherRepository.fetchDestinationForecastSummary(cleanDest, safeDays)
            ?: "Mild travel weather (pack versatile layers)"

        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val profileJson = json.encodeToString(
            StudioProfilePayload(
                skinUndertone = profile.skinUndertone.ifBlank { "Neutral" },
                skinDepthAndContrast = profile.skinDepthAndContrast.ifBlank { "Medium" },
                bodyShapeAndProportions = profile.bodyShapeAndProportions.ifBlank { "Balanced" },
                bestColors = profile.bestColors,
                colorsToAvoid = profile.colorsToAvoid,
                flatteringSilhouettes = profile.flatteringSilhouettes
            )
        )
        val closetJson = json.encodeToString(
            items.map {
                StudioClosetItem(
                    id = it.id,
                    name = it.name,
                    category = it.category,
                    primaryColor = it.primaryColor,
                    fabricWeight = it.fabricWeight,
                    formality = it.formality,
                    fit = it.fit
                )
            }
        )

        val budgetText = "${profile.currencySymbol}${profile.budgetMin} - ${profile.currencySymbol}${profile.budgetMax}"
        val response = geminiClient.planTripPacking(
            destination = cleanDest,
            days = safeDays,
            weatherSummary = weatherSummary,
            occasions = occasions.ifEmpty { listOf("Sightseeing", "Casual Dinner") },
            budgetText = budgetText,
            profileJson = profileJson,
            closetInventoryJson = closetJson
        )

        val validIds = items.map { it.id }.toSet()
        val packedIds = response.packingItemIds.filter { validIds.contains(it) }.distinct()
        val schedule = response.daySchedule.map { day ->
            TripDayPlan(
                dayNumber = day.dayNumber,
                occasion = day.occasion,
                outfitTitle = day.outfitTitle,
                itemIds = day.itemIds.filter { validIds.contains(it) }.distinct(),
                stylingTip = day.stylingTip
            )
        }
        val buySuggestions = response.buySuggestions.map { s ->
            TripBuySuggestion(
                itemTitle = s.itemTitle,
                category = s.category,
                whyNeededForWeather = s.whyNeededForWeather,
                colorAndFitAdvice = s.colorAndFitAdvice,
                estimatedPriceRange = s.estimatedPriceRange,
                searchQuery = s.searchQuery.ifBlank { s.itemTitle }
            )
        }
        val finalPackedIds = (packedIds + schedule.flatMap { it.itemIds }).distinct()

        val plan = PackingPlanEntity(
            id = UUID.randomUUID().toString(),
            destination = cleanDest,
            days = safeDays,
            weatherSummary = weatherSummary,
            occasions = occasions,
            packingItemIds = finalPackedIds,
            checkedItemIds = emptyList(),
            dayScheduleJson = json.encodeToString(schedule),
            packingTips = response.packingTips,
            buySuggestionsJson = json.encodeToString(buySuggestions)
        )
        packingPlanDao.upsert(plan)
        return plan
    }

    suspend fun togglePackedItem(planId: String, itemId: String) {
        val plan = packingPlanDao.getById(planId) ?: return
        val updated = if (plan.checkedItemIds.contains(itemId)) {
            plan.checkedItemIds - itemId
        } else {
            plan.checkedItemIds + itemId
        }
        packingPlanDao.updateCheckedItems(planId, updated)
    }

    suspend fun deletePackingPlan(id: String) {
        packingPlanDao.deleteById(id)
    }

    fun decodeDaySchedule(dayScheduleJson: String): List<TripDayPlan> {
        return runCatching { json.decodeFromString<List<TripDayPlan>>(dayScheduleJson) }
            .getOrDefault(emptyList())
    }

    fun decodeBuySuggestions(buySuggestionsJson: String): List<TripBuySuggestion> {
        return runCatching { json.decodeFromString<List<TripBuySuggestion>>(buySuggestionsJson) }
            .getOrDefault(emptyList())
    }

    suspend fun analyzeHairstyleFromUris(
        uris: List<Uri>,
        age: Int,
        dailyLife: String,
        hairNotes: String?
    ): HairstyleCheckEntity {
        val savedPaths = uris.take(3).mapNotNull { imageStorage.saveHairstylePhotoFromUri(it) }
        if (savedPaths.isEmpty()) {
            throw IllegalArgumentException("Could not save face/hair photo(s).")
        }
        return runHairstyleAnalysis(savedPaths, age, dailyLife, hairNotes)
    }

    suspend fun analyzeHairstyleFromProfilePhotos(
        sourcePaths: List<String>,
        age: Int,
        dailyLife: String,
        hairNotes: String?
    ): HairstyleCheckEntity {
        val savedPaths = sourcePaths.take(3).mapNotNull { imageStorage.copyFileAsHairstylePhoto(it) }
        if (savedPaths.isEmpty()) {
            throw IllegalArgumentException("Could not load profile photo(s).")
        }
        return runHairstyleAnalysis(savedPaths, age, dailyLife, hairNotes)
    }

    private suspend fun runHairstyleAnalysis(
        savedPaths: List<String>,
        age: Int,
        dailyLife: String,
        hairNotes: String?
    ): HairstyleCheckEntity {
        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val profileJson = json.encodeToString(
            StudioProfilePayload(
                skinUndertone = profile.skinUndertone.ifBlank { "Neutral" },
                skinDepthAndContrast = profile.skinDepthAndContrast.ifBlank { "Medium" },
                bodyShapeAndProportions = profile.bodyShapeAndProportions.ifBlank { "Balanced" },
                bestColors = profile.bestColors,
                colorsToAvoid = profile.colorsToAvoid,
                flatteringSilhouettes = profile.flatteringSilhouettes
            )
        )

        val result = try {
            geminiClient.analyzeHairstyle(savedPaths, age.coerceIn(10, 99), dailyLife, hairNotes, profileJson)
        } catch (e: Exception) {
            savedPaths.forEach { imageStorage.deleteFileQuietly(it) }
            throw e
        }

        val suggestions = result.suggestions.map { dto ->
            HairstyleSuggestion(
                id = UUID.randomUUID().toString(),
                name = dto.name,
                whyItFitsFaceAndAge = dto.whyItFitsFaceAndAge,
                dailyMaintenanceNote = dto.dailyMaintenanceNote,
                barberInstructions = dto.barberInstructions,
                stylingProducts = dto.stylingProducts,
                tryOnPrompt = dto.tryOnPrompt,
                savedTryOnImagePath = null
            )
        }

        val entity = HairstyleCheckEntity(
            id = UUID.randomUUID().toString(),
            imagePath = savedPaths.first(),
            imagePaths = savedPaths,
            age = age.coerceIn(10, 99),
            dailyLife = dailyLife,
            hairNotes = hairNotes?.trim()?.takeIf { it.isNotBlank() },
            faceShape = result.faceShape,
            hairTypeAndDensity = result.hairTypeAndDensity,
            currentHaircutScore = result.currentHaircutScore.coerceIn(1, 10),
            currentHaircutVerdict = result.currentHaircutVerdict,
            whatsWorking = result.whatsWorking,
            quickGroomingTweaks = result.quickGroomingTweaks,
            suggestionsJson = json.encodeToString(suggestions)
        )
        hairstyleCheckDao.upsert(entity)
        return entity
    }

    suspend fun attachHairstyleTryOn(
        checkId: String,
        suggestionId: String,
        uri: Uri
    ) {
        val check = hairstyleCheckDao.getById(checkId) ?: return
        val savedPath = imageStorage.saveTryOnFromUri(uri, "hair_${suggestionId.take(6)}")
            ?: throw IllegalArgumentException("Could not load selected image.")
        val updated = decodeHairstyleSuggestions(check.suggestionsJson).map { s ->
            if (s.id == suggestionId) {
                imageStorage.deleteFileQuietly(s.savedTryOnImagePath)
                s.copy(savedTryOnImagePath = savedPath)
            } else {
                s
            }
        }
        hairstyleCheckDao.updateSuggestionsJson(checkId, json.encodeToString(updated))
    }

    suspend fun deleteHairstyleCheck(check: HairstyleCheckEntity) {
        (listOf(check.imagePath) + check.imagePaths).distinct().forEach {
            imageStorage.deleteFileQuietly(it)
        }
        decodeHairstyleSuggestions(check.suggestionsJson).forEach { s ->
            imageStorage.deleteFileQuietly(s.savedTryOnImagePath)
        }
        hairstyleCheckDao.deleteById(check.id)
    }

    fun decodeHairstyleSuggestions(jsonText: String): List<HairstyleSuggestion> {
        return runCatching { json.decodeFromString<List<HairstyleSuggestion>>(jsonText) }
            .getOrDefault(emptyList())
    }
}
