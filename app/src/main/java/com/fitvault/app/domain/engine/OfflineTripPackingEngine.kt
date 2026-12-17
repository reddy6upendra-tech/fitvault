package com.fitvault.app.domain.engine

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.PackingPlanEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.domain.model.TripBuySuggestion
import com.fitvault.app.domain.model.TripDayPlan
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class OfflineTripPackingEngine(
    private val json: Json = Json { encodeDefaults = true }
) {
    fun buildPackingPlan(
        destination: String,
        days: Int,
        weatherSummary: String,
        occasions: List<String>,
        items: List<ClothingItemEntity>,
        profile: UserProfileEntity
    ): PackingPlanEntity {
        val safeDays = days.coerceIn(1, 14)
        val cleanOccasions = occasions.ifEmpty { listOf("Sightseeing", "Casual Dinner") }
        val wLower = weatherSummary.lowercase()
        val isCold = listOf("cold", "cool", "chill", "winter", "snow", "5°", "8°", "10°", "12°", "14°", "16°").any { it in wLower }
        val isHot = !isCold && listOf("hot", "warm", "sunny", "humid", "beach", "28°", "30°", "32°", "35°").any { it in wLower }
        val isRainy = listOf("rain", "shower", "storm", "wet", "monsoon", "drizzle").any { it in wLower }

        val byCat = items.groupBy { it.category.uppercase() }
        val tops = byCat["TOP"].orEmpty()
        val bottoms = byCat["BOTTOM"].orEmpty()
        val outerwear = byCat["OUTERWEAR"].orEmpty()
        val footwear = byCat["FOOTWEAR"].orEmpty()
        val accessories = byCat["ACCESSORY"].orEmpty()
        val fullBodies = byCat["FULL_BODY"].orEmpty()
        val ethnics = byCat["ETHNIC"].orEmpty()

        fun weatherScore(item: ClothingItemEntity): Int {
            var s = 0
            if (OnDeviceColorUtils.isNeutralColor(item.primaryColor, item.colorHex)) s += 14
            if (isHot) {
                when (item.fabricWeight) {
                    "LIGHT_SUMMER" -> s += 20
                    "ALL_SEASON" -> s += 8
                    "HEAVY_WINTER" -> s -= 25
                }
            } else if (isCold) {
                when (item.fabricWeight) {
                    "HEAVY_WINTER" -> s += 20
                    "ALL_SEASON" -> s += 10
                    "LIGHT_SUMMER" -> s -= 8
                }
            }
            if (isRainy && item.fabricWeight == "WATER_RESISTANT") s += 25
            return s
        }

        // Capsule sizing: minimal pieces for maximum re-wear
        val topNeed = ((safeDays + 1) / 2).coerceIn(2, 7)
        val bottomNeed = ((safeDays + 2) / 3).coerceIn(1, 3)

        val pickedTops = tops.sortedByDescending { weatherScore(it) }.take(topNeed)
        val pickedBottoms = bottoms.sortedByDescending { weatherScore(it) }.take(bottomNeed)
        val pickedFull = if (pickedTops.isEmpty() || pickedBottoms.isEmpty() || safeDays >= 4) {
            fullBodies.sortedByDescending { weatherScore(it) }.take(1)
        } else emptyList()
        val pickedEthnics = if (cleanOccasions.any { it.contains("festive", true) || it.contains("wedding", true) }) {
            ethnics.take(1)
        } else emptyList()

        val pickedOuter = if (isCold || isRainy || safeDays >= 3) {
            outerwear.sortedByDescending { weatherScore(it) }.take(if (isCold) 2 else 1)
        } else emptyList()

        val pickedShoes = footwear.sortedByDescending { weatherScore(it) }.take(if (safeDays >= 4) 2 else 1)
        val pickedAcc = accessories.take(2)

        val capsuleItems = (pickedTops + pickedBottoms + pickedFull + pickedEthnics + pickedOuter + pickedShoes + pickedAcc)
            .distinctBy { it.id }

        val daySchedule = (1..safeDays).map { dayNum ->
            val occ = cleanOccasions[(dayNum - 1) % cleanOccasions.size]
            val dayPieces = mutableListOf<ClothingItemEntity>()
            val useFull = pickedFull.isNotEmpty() && dayNum % 4 == 0
            if (useFull) {
                dayPieces += pickedFull.first()
            } else {
                if (pickedTops.isNotEmpty()) dayPieces += pickedTops[(dayNum - 1) % pickedTops.size]
                if (pickedBottoms.isNotEmpty()) dayPieces += pickedBottoms[(dayNum - 1) / 2 % pickedBottoms.size]
            }
            if (pickedOuter.isNotEmpty() && (isCold || isRainy || occ.contains("dinner", true) || occ.contains("night", true))) {
                dayPieces += pickedOuter[(dayNum - 1) % pickedOuter.size]
            }
            if (pickedShoes.isNotEmpty()) {
                val shoeIdx = if (occ.contains("dinner", true) || occ.contains("formal", true)) {
                    pickedShoes.lastIndex
                } else {
                    0
                }
                dayPieces += pickedShoes[shoeIdx]
            }
            if (pickedAcc.isNotEmpty()) {
                dayPieces += pickedAcc.first()
            }

            val cleanDayPieces = dayPieces.distinctBy { it.id }
            val title = cleanDayPieces.take(2).joinToString(" + ") { it.subCategory }.ifBlank { "Travel Fit" }
            val tip = when {
                isRainy -> "Keep footwear dry & layer with your outer piece for sudden showers."
                isCold -> "Layer your base top under outerwear for warm, easy transitions."
                isHot -> "Breathable fabrics first — keep accessories light for daytime $occ."
                else -> "Re-wear your anchor bottom and swap tops to keep your bag light."
            }
            TripDayPlan(
                dayNumber = dayNum,
                occasion = occ,
                outfitTitle = "Day $dayNum: $title",
                itemIds = cleanDayPieces.map { it.id },
                stylingTip = tip
            )
        }

        val buySuggestions = mutableListOf<TripBuySuggestion>()
        val budget = "${profile.currencySymbol}${profile.budgetMin}–${profile.currencySymbol}${profile.budgetMax}"
        if (isRainy && outerwear.none { it.fabricWeight == "WATER_RESISTANT" }) {
            buySuggestions += TripBuySuggestion(
                itemTitle = "Packable Water-Resistant Windbreaker",
                category = "OUTERWEAR",
                whyNeededForWeather = "Forecast in $destination mentions rain/showers.",
                colorAndFitAdvice = "Neutral olive, navy, or black shell that folds into your daypack.",
                estimatedPriceRange = budget,
                searchQuery = "packable water resistant windbreaker jacket"
            )
        }
        if (isCold && outerwear.none { it.fabricWeight == "HEAVY_WINTER" }) {
            buySuggestions += TripBuySuggestion(
                itemTitle = "Lightweight Insulating Layer / Fleece",
                category = "OUTERWEAR",
                whyNeededForWeather = "Cool temperatures expected in $destination.",
                colorAndFitAdvice = "Mid-weight neutral layer to wear over any tee or shirt.",
                estimatedPriceRange = budget,
                searchQuery = "lightweight warm travel jacket fleece"
            )
        }
        if (pickedShoes.isEmpty()) {
            buySuggestions += TripBuySuggestion(
                itemTitle = "All-Day Walking Sneakers",
                category = "FOOTWEAR",
                whyNeededForWeather = "No travel footwear found in your closet.",
                colorAndFitAdvice = "Off-white or charcoal cushioned sneakers that match every bottom.",
                estimatedPriceRange = budget,
                searchQuery = "comfortable neutral walking sneakers"
            )
        }

        val packingTips = buildString {
            append("Packed ${capsuleItems.size} versatile pieces for $safeDays days in $destination. ")
            append("Bottoms are rotated every 2 days to save luggage space. ")
            if (isCold) append("Wear your heaviest layer on the plane/train to save bag volume.")
            else if (isHot) append("Roll breathable tops to prevent wrinkles and stay cool.")
            else append("Stick to neutral anchors so every top pairs with every bottom.")
        }

        val allPackedIds = (capsuleItems.map { it.id } + daySchedule.flatMap { it.itemIds }).distinct()
        return PackingPlanEntity(
            id = UUID.randomUUID().toString(),
            destination = destination,
            days = safeDays,
            weatherSummary = weatherSummary,
            occasions = cleanOccasions,
            packingItemIds = allPackedIds,
            checkedItemIds = emptyList(),
            dayScheduleJson = json.encodeToString(daySchedule),
            packingTips = packingTips,
            buySuggestionsJson = json.encodeToString(buySuggestions)
        )
    }
}
