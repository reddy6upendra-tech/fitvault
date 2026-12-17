package com.fitvault.app.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.fitvault.app.AppConfig
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val id: Int = 1,
    val displayName: String = "",
    val fullBodyImagePaths: List<String> = emptyList(),
    val skinUndertone: String = "",
    val skinDepthAndContrast: String = "",
    val bodyShapeAndProportions: String = "",
    val faceShape: String = "",
    val seasonalPalette: String = "",
    val ageGroup: String = "18–25",
    val fitPreference: String = "Regular",
    val dailyEnvironment: String = "Campus / Casual",
    val climateZone: String = "Moderate / Mixed",
    val bestColors: List<String> = emptyList(),
    val colorsToAvoid: List<String> = emptyList(),
    val flatteringSilhouettes: List<String> = emptyList(),
    val aiStyleSummary: String = "",
    val targetAesthetics: List<String> = listOf("College Smart Casual", "Minimalist"),
    val budgetMin: Int = 800,
    val budgetMax: Int = 3500,
    val currencySymbol: String = "₹",
    val preferredStores: List<String> = AppConfig.DEFAULT_STORES,
    val manualCityName: String? = null,
    val manualLat: Double? = null,
    val manualLon: Double? = null,
    val preferGpsForWeather: Boolean = true,
    val styleGender: String = "Unisex",
    val weekdayOccasion: String = "College Daily",
    val morningNotificationEnabled: Boolean = true,
    val notificationHour: Int = 7,
    val notificationMinute: Int = 30,
    val onboardingCompleted: Boolean = false,
    val profileAnalyzedAt: Long? = null
)

@Serializable
@Entity(tableName = "clothing_items")
data class ClothingItemEntity(
    @PrimaryKey
    val id: String,
    val originalImagePath: String,
    val cutoutImagePath: String,
    val name: String,
    val category: String,
    val subCategory: String,
    val primaryColor: String,
    val secondaryColors: List<String>,
    val colorHex: String,
    val pattern: String,
    val fabricWeight: String,
    val formality: String,
    val fit: String,
    val styleTags: List<String>,
    val availabilityStatus: String = "CLEAN",
    val wearCount: Int = 0,
    val lastWornTimestamp: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "cooldown_rules")
data class CooldownRuleEntity(
    @PrimaryKey
    val category: String,
    val cooldownDays: Int
) {
    companion object {
        const val EXACT_OUTFIT_COMBO = "EXACT_OUTFIT_COMBO"

        fun defaultRules(): List<CooldownRuleEntity> = listOf(
            CooldownRuleEntity("TOP", 7),
            CooldownRuleEntity("BOTTOM", 3),
            CooldownRuleEntity("OUTERWEAR", 4),
            CooldownRuleEntity("FOOTWEAR", 0),
            CooldownRuleEntity("ACCESSORY", 0),
            CooldownRuleEntity("ETHNIC", 14),
            CooldownRuleEntity(EXACT_OUTFIT_COMBO, 21)
        )
    }
}

@Serializable
@Entity(tableName = "outfits")
data class OutfitEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val occasion: String,
    val customPrompt: String? = null,
    val itemIds: List<String>,
    val stylingNotes: String,
    val bodyAndSkinMatchReason: String,
    val weatherMatchNote: String? = null,
    val tryOnImagePath: String? = null,
    val feedbackScore: Int = 0,
    val feedbackNote: String? = null,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "wear_logs")
data class WearLogEntity(
    @PrimaryKey
    val id: String,
    val dateEpochDay: Long,
    val outfitId: String? = null,
    val itemIds: List<String>,
    val occasion: String,
    val weatherSummary: String? = null,
    val notes: String? = null,
    val tryOnImagePath: String? = null
)

@Entity(tableName = "shopping_recommendations")
data class ShoppingRecommendationEntity(
    @PrimaryKey
    val id: String,
    val itemTitle: String,
    val category: String,
    val colorAndFitAdvice: String,
    val whyItFitsUser: String,
    val unlocksNewOutfitsCount: Int,
    val pairsWithItemIds: List<String>,
    val estimatedPriceRange: String,
    val searchQuery: String,
    val isPurchased: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "packing_plans")
data class PackingPlanEntity(
    @PrimaryKey
    val id: String,
    val destination: String,
    val days: Int,
    val weatherSummary: String,
    val occasions: List<String>,
    val packingItemIds: List<String>,
    val checkedItemIds: List<String> = emptyList(),
    val dayScheduleJson: String,
    val packingTips: String = "",
    val buySuggestionsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mirror_checks")
data class MirrorCheckEntity(
    @PrimaryKey
    val id: String,
    val imagePath: String,
    val occasion: String? = null,
    val overallScore: Int,
    val colorHarmonyScore: Int,
    val proportionVerdict: String,
    val whatsWorking: List<String>,
    val instantTweaks: List<String>,
    val summaryFeedback: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey
    val id: Int = 1,
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val currentTempC: Double,
    val highTempC: Double,
    val lowTempC: Double,
    val humidityPercent: Int,
    val precipProbabilityPercent: Int,
    val weatherCode: Int,
    val conditionLabel: String,
    val fetchedAtMillis: Long
)

@Entity(tableName = "hairstyle_checks")
data class HairstyleCheckEntity(
    @PrimaryKey
    val id: String,
    val imagePath: String,
    val imagePaths: List<String> = emptyList(),
    val age: Int,
    val dailyLife: String,
    val hairNotes: String? = null,
    val faceShape: String,
    val hairTypeAndDensity: String,
    val currentHaircutScore: Int,
    val currentHaircutVerdict: String,
    val whatsWorking: List<String>,
    val quickGroomingTweaks: List<String>,
    val suggestionsJson: String,
    val createdAt: Long = System.currentTimeMillis()
)
