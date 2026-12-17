package com.fitvault.app.data.repository

import com.fitvault.app.data.local.db.ClothingItemDao
import com.fitvault.app.data.local.db.ShoppingDao
import com.fitvault.app.data.local.db.ShoppingRecommendationEntity
import com.fitvault.app.data.local.db.UserProfileDao
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.remote.gemini.GeminiClient
import com.fitvault.app.domain.engine.OfflineGapEngine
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
    private val geminiClient: GeminiClient,
    private val offlineGapEngine: OfflineGapEngine = OfflineGapEngine()
) {
    fun observeRecommendations(): Flow<List<ShoppingRecommendationEntity>> = shoppingDao.observeAll()

    suspend fun analyzeWardrobeGaps(
        occasion: String = "Everyday / Versatile",
        focusMode: String = "ALL"
    ): List<ShoppingRecommendationEntity> {
        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val items = clothingItemDao.getAll()
        val entities = offlineGapEngine.analyzeGaps(
            profile = profile,
            items = items,
            occasion = occasion,
            focusMode = focusMode
        )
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
