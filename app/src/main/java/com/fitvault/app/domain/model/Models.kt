package com.fitvault.app.domain.model

import com.fitvault.app.data.local.db.ClothingItemEntity
import kotlinx.serialization.Serializable

data class WardrobeIntakeProgress(
    val isRunning: Boolean = false,
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val currentLabel: String = "",
    val errors: List<String> = emptyList(),
    val recentItemIds: List<String> = emptyList()
)

data class CooldownStatus(
    val item: ClothingItemEntity,
    val isClean: Boolean,
    val isEligible: Boolean,
    val daysRemaining: Int,
    val cooldownDaysForCategory: Int
) {
    val unlocksTomorrow: Boolean get() = isClean && !isEligible && daysRemaining == 1
}

data class WardrobeFilterResult(
    val eligibleItems: List<ClothingItemEntity>,
    val cleanTotalCount: Int,
    val cooldownStatuses: List<CooldownStatus>,
    val recentExactComboSets: List<Set<String>>,
    val exactComboCooldownDays: Int
)

data class WardrobeStats(
    val totalItems: Int = 0,
    val cleanItemsCount: Int = 0,
    val laundryCount: Int = 0,
    val currentStreakDays: Int = 0,
    val mostWornItem: ClothingItemEntity? = null,
    val neverWornCount: Int = 0,
    val unlocksTomorrowCount: Int = 0
)

data class PendingLaundryBanner(
    val itemIds: List<String>,
    val message: String
)

@Serializable
data class TripDayPlan(
    val dayNumber: Int = 1,
    val occasion: String = "Travel",
    val outfitTitle: String = "",
    val itemIds: List<String> = emptyList(),
    val stylingTip: String = ""
)

@Serializable
data class TripBuySuggestion(
    val itemTitle: String = "",
    val category: String = "ACCESSORY",
    val whyNeededForWeather: String = "",
    val colorAndFitAdvice: String = "",
    val estimatedPriceRange: String = "",
    val searchQuery: String = ""
)

@Serializable
data class HairstyleSuggestion(
    val id: String = "",
    val name: String = "",
    val whyItFitsFaceAndAge: String = "",
    val dailyMaintenanceNote: String = "",
    val barberInstructions: String = "",
    val stylingProducts: String = "",
    val tryOnPrompt: String = "",
    val savedTryOnImagePath: String? = null
)

object OutfitFeedbackPresets {
    val positiveNotes = listOf(
        "Great colors",
        "Love the silhouette",
        "Super comfy vibe",
        "Very sharp"
    )
    val negativeNotes = listOf(
        "Too formal",
        "Too tight",
        "Colors clash",
        "Doesn't suit my style"
    )
}
