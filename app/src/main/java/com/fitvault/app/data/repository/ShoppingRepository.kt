package com.fitvault.app.data.repository

import com.fitvault.app.data.local.db.ClothingItemDao
import com.fitvault.app.data.local.db.ShoppingDao
import com.fitvault.app.data.local.db.ShoppingRecommendationEntity
import com.fitvault.app.data.local.db.UserProfileDao
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.remote.gemini.GeminiClient
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
private data class ClosetSummaryItem(
    val id: String,
    val name: String,
    val category: String,
    val subCategory: String,
    val primaryColor: String,
    val fit: String,
    val formality: String,
    val fabricWeight: String
)

@Serializable
private data class ProfileSummaryPayload(
    val styleGender: String,
    val skinUndertone: String,
    val skinDepthAndContrast: String,
    val bodyShapeAndProportions: String,
    val bestColors: List<String>,
    val colorsToAvoid: List<String>,
    val flatteringSilhouettes: List<String>,
    val aiStyleSummary: String
)

class ShoppingRepository(
    private val shoppingDao: ShoppingDao,
    private val clothingItemDao: ClothingItemDao,
    private val userProfileDao: UserProfileDao,
    private val geminiClient: GeminiClient
) {
    private val json = Json { encodeDefaults = true }

    fun observeRecommendations(): Flow<List<ShoppingRecommendationEntity>> = shoppingDao.observeAll()

    suspend fun analyzeWardrobeGaps(
        occasion: String = "Everyday / Versatile",
        focusMode: String = "ALL"
    ): List<ShoppingRecommendationEntity> {
        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val items = clothingItemDao.getAll()
        val validIds = items.map { it.id }.toSet()

        val profileJson = json.encodeToString(
            ProfileSummaryPayload(
                styleGender = profile.styleGender,
                skinUndertone = profile.skinUndertone.ifBlank { "Neutral" },
                skinDepthAndContrast = profile.skinDepthAndContrast.ifBlank { "Medium" },
                bodyShapeAndProportions = profile.bodyShapeAndProportions.ifBlank { "Balanced" },
                bestColors = profile.bestColors,
                colorsToAvoid = profile.colorsToAvoid,
                flatteringSilhouettes = profile.flatteringSilhouettes,
                aiStyleSummary = profile.aiStyleSummary
            )
        )
        val closetJson = json.encodeToString(
            items.map {
                ClosetSummaryItem(
                    id = it.id,
                    name = it.name,
                    category = it.category,
                    subCategory = it.subCategory,
                    primaryColor = it.primaryColor,
                    fit = it.fit,
                    formality = it.formality,
                    fabricWeight = it.fabricWeight
                )
            }
        )
        val budgetText = "${profile.currencySymbol}${profile.budgetMin} - ${profile.currencySymbol}${profile.budgetMax}"

        val response = geminiClient.analyzeWardrobeGaps(
            profileJson = profileJson,
            closetInventoryJson = closetJson,
            aesthetics = profile.targetAesthetics,
            budgetText = budgetText,
            occasion = occasion,
            focusMode = focusMode
        )

        val now = System.currentTimeMillis()
        val entities = response.recommendations
            .sortedByDescending { it.unlocksNewOutfitsCount }
            .map { dto ->
                ShoppingRecommendationEntity(
                    id = UUID.randomUUID().toString(),
                    itemTitle = dto.itemTitle,
                    category = dto.category,
                    colorAndFitAdvice = dto.colorAndFitAdvice,
                    whyItFitsUser = dto.whyItFitsUser,
                    unlocksNewOutfitsCount = dto.unlocksNewOutfitsCount.coerceAtLeast(1),
                    pairsWithItemIds = dto.pairsWithItemIds.filter { validIds.contains(it) }.distinct(),
                    estimatedPriceRange = dto.estimatedPriceRange,
                    searchQuery = dto.searchQuery.ifBlank { dto.itemTitle },
                    isPurchased = false,
                    createdAt = now
                )
            }

        shoppingDao.clearUnpurchased()
        shoppingDao.upsertAll(entities)
        return entities
    }

    suspend fun setPurchased(id: String, purchased: Boolean) {
        shoppingDao.setPurchased(id, purchased)
    }

    suspend fun deleteRecommendation(id: String) {
        shoppingDao.deleteById(id)
    }
}
