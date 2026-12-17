package com.fitvault.app.domain.engine

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.db.WeatherCacheEntity
import com.fitvault.app.data.remote.gemini.GeneratedOutfitDto
import com.fitvault.app.data.remote.gemini.OutfitGenerationResponse
import kotlin.math.roundToInt

class OfflineStylistEngine {

    private data class ScoredCandidate(
        val itemIds: List<String>,
        val items: List<ClothingItemEntity>,
        val score: Int,
        val weatherNote: String,
        val colorReason: String,
        val heroId: String
    )

    fun generateOutfits(
        profile: UserProfileEntity,
        eligibleItems: List<ClothingItemEntity>,
        weather: WeatherCacheEntity?,
        occasion: String,
        customPrompt: String?,
        recentExactComboSets: List<Set<String>>,
        likedOutfits: List<OutfitEntity>,
        dislikedOutfits: List<OutfitEntity>,
        outfitCount: Int = 3,
        previouslyShownComboSets: List<Set<String>> = emptyList(),
        shuffleSeed: Long = 0L
    ): OutfitGenerationResponse {
        if (eligibleItems.size < 2) return OutfitGenerationResponse()
        val rng = if (shuffleSeed != 0L) kotlin.random.Random(shuffleSeed) else null
        val shownSet = previouslyShownComboSets.toSet()

        val promptWords = customPrompt.orEmpty()
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

        val fallbackTemp = when {
            "cool" in profile.climateZone.lowercase() -> 18.0
            "hot" in profile.climateZone.lowercase() -> 31.0
            else -> 25.0
        }
        val tempC = weather?.currentTempC ?: fallbackTemp
        val precipPct = weather?.precipProbabilityPercent ?: 0
        val isCool = tempC <= 20.5 || promptWords.any { it in setOf("cold", "chilly", "windy", "winter", "jacket", "layer") }
        val isHot = tempC >= 28.5 && !isCool
        val isRainy = precipPct >= 35 || ("cool" in profile.climateZone.lowercase() && "rain" in profile.climateZone.lowercase() && weather == null) ||
            promptWords.any { it in setOf("rain", "rainy", "monsoon", "wet") }

        val likedItemIds = likedOutfits
            .flatMap { it.itemIds }
            .toSet()
        val dislikedCombos = dislikedOutfits
            .map { it.itemIds.toSet() }
            .filter { it.isNotEmpty() }

        val byCat = eligibleItems.groupBy { it.category.uppercase() }
        val tops = byCat["TOP"].orEmpty()
        val bottoms = byCat["BOTTOM"].orEmpty()
        val fullBodies = byCat["FULL_BODY"].orEmpty()
        val ethnics = byCat["ETHNIC"].orEmpty()
        val outerwear = byCat["OUTERWEAR"].orEmpty()
        val footwear = byCat["FOOTWEAR"].orEmpty()
        val accessories = byCat["ACCESSORY"].orEmpty()

        val candidates = mutableListOf<ScoredCandidate>()

        fun scoreItemContext(item: ClothingItemEntity): Int {
            var s = 0
            // Occasion formality matching
            s += formalityScore(occasion, item.formality)

            // Weather matching
            when {
                isHot -> when (item.fabricWeight) {
                    "LIGHT_SUMMER" -> s += 16
                    "ALL_SEASON" -> s += 6
                    "HEAVY_WINTER" -> s -= 24
                }
                isCool -> when (item.fabricWeight) {
                    "HEAVY_WINTER" -> s += 18
                    "ALL_SEASON" -> s += 8
                    "LIGHT_SUMMER" -> s -= 10
                }
                else -> if (item.fabricWeight == "ALL_SEASON") s += 6
            }
            if (isRainy) {
                if (item.fabricWeight == "WATER_RESISTANT") s += 20
                val lightCol = item.primaryColor.lowercase() in setOf("white", "off-white", "cream")
                if (lightCol && item.category == "BOTTOM") s -= 10
            }

            // Custom prompt keyword matching
            if (promptWords.isNotEmpty()) {
                val hay = "${item.name} ${item.subCategory} ${item.primaryColor} ${item.fit} ${item.styleTags.joinToString(" ")}".lowercase()
                val matches = promptWords.count { hay.contains(it) }
                s += matches * 18
            }

            // Rotation preference (fresh / less worn items get gentle priority)
            s += (10 - item.wearCount.coerceAtMost(10))

            // Profile fit & daily environment alignment
            val prefFitLower = profile.fitPreference.lowercase()
            val itemFitLower = item.fit.lowercase()
            when {
                "slim" in prefFitLower && "slim" in itemFitLower -> s += 12
                "relaxed" in prefFitLower && ("relaxed" in itemFitLower || "oversized" in itemFitLower) -> s += 12
                "regular" in prefFitLower && "regular" in itemFitLower -> s += 10
            }
            val envLower = profile.dailyEnvironment.lowercase()
            if ("office" in envLower && item.formality in setOf("FORMAL", "SMART_CASUAL")) s += 8
            if ("street" in envLower && item.fit.equals("Relaxed", true)) s += 6

            // Positive feedback bias
            if (likedItemIds.contains(item.id)) s += 8
            return s
        }

        // Standard Top + Bottom combinations
        if (tops.isNotEmpty() && bottoms.isNotEmpty()) {
            val rankedTops = tops
                .sortedByDescending { scoreItemContext(it) + (rng?.nextInt(0, 10) ?: 0) }
                .take(14)
            val rankedBottoms = bottoms
                .sortedByDescending { scoreItemContext(it) + (rng?.nextInt(0, 10) ?: 0) }
                .take(14)

            for (top in rankedTops) {
                for (bottom in rankedBottoms) {
                    val baseScore = scoreItemContext(top) + scoreItemContext(bottom) +
                        formalityPairBonus(top.formality, bottom.formality)

                    val pickedItems = mutableListOf(top, bottom)

                    // Optional Outerwear for cool/rainy days or layering prompts
                    val explicitOuterPrompt = promptWords.any { it in setOf("jacket", "layer", "hoodie", "blazer", "outerwear") }
                    val wantsLayer = isCool || isRainy || explicitOuterPrompt
                    if (wantsLayer && outerwear.isNotEmpty()) {
                        val bestOuter = outerwear
                            .filter { outer -> explicitOuterPrompt || formalityPairBonus(top.formality, outer.formality) >= 0 }
                            .maxByOrNull { outer ->
                                scoreItemContext(outer) +
                                    formalityPairBonus(top.formality, outer.formality) +
                                    (rng?.nextInt(0, 12) ?: 0) +
                                    OnDeviceColorUtils.scoreOutfitColors(
                                        listOf(
                                            top.primaryColor to top.colorHex,
                                            bottom.primaryColor to bottom.colorHex,
                                            outer.primaryColor to outer.colorHex
                                        ),
                                        profile.bestColors,
                                        profile.colorsToAvoid
                                    )
                            }
                        if (bestOuter != null) pickedItems.add(bestOuter)
                    }

                    // Best matching footwear (try alternative shoes if top pick forms a recently worn/disliked combo)
                    if (footwear.isNotEmpty()) {
                        val rankedShoes = footwear.sortedByDescending { shoe ->
                            scoreItemContext(shoe) +
                                (rng?.nextInt(0, 12) ?: 0) +
                                formalityPairBonus(top.formality, shoe.formality) +
                                OnDeviceColorUtils.scoreOutfitColors(
                                    pickedItems.map { it.primaryColor to it.colorHex } + (shoe.primaryColor to shoe.colorHex),
                                    profile.bestColors,
                                    profile.colorsToAvoid
                                )
                        }
                        val bestAcc = if (accessories.isNotEmpty() && pickedItems.size < 4) {
                            accessories.maxByOrNull { acc ->
                                scoreItemContext(acc) + (rng?.nextInt(0, 10) ?: 0) + formalityPairBonus(top.formality, acc.formality)
                            }
                        } else null

                        var chosen = false
                        for (shoe in rankedShoes.take(3)) {
                            val trial = pickedItems + shoe + listOfNotNull(bestAcc)
                            val trialSet = trial.map { it.id }.toSet()
                            if (recentExactComboSets.none { it == trialSet } && dislikedCombos.none { it == trialSet }) {
                                pickedItems.add(shoe)
                                if (bestAcc != null) pickedItems.add(bestAcc)
                                chosen = true
                                break
                            }
                        }
                        if (!chosen) {
                            pickedItems.add(rankedShoes.first())
                            if (bestAcc != null) pickedItems.add(bestAcc)
                        }
                    } else if (accessories.isNotEmpty() && pickedItems.size < 5) {
                        val bestAcc = accessories.maxByOrNull { acc ->
                            scoreItemContext(acc) + (rng?.nextInt(0, 10) ?: 0) + formalityPairBonus(top.formality, acc.formality)
                        }
                        if (bestAcc != null) pickedItems.add(bestAcc)
                    }

                    val ids = pickedItems.map { it.id }.distinct()
                    val comboSet = ids.toSet()
                    if (recentExactComboSets.any { it == comboSet } || dislikedCombos.any { it == comboSet }) {
                        continue
                    }

                    val colorScore = OnDeviceColorUtils.scoreOutfitColors(
                        colorsAndHexes = pickedItems.map { it.primaryColor to it.colorHex },
                        bestColors = profile.bestColors,
                        avoidColors = profile.colorsToAvoid
                    )
                    val repeatPenalty = if (comboSet in shownSet) -90 else 0
                    val jitter = rng?.nextInt(0, 14) ?: 0

                    candidates.add(
                        ScoredCandidate(
                            itemIds = ids,
                            items = pickedItems,
                            score = baseScore + colorScore + repeatPenalty + jitter,
                            weatherNote = buildWeatherNote(weather, pickedItems, isCool, isHot, isRainy),
                            colorReason = buildProfileColorReason(profile, pickedItems, occasion),
                            heroId = top.id
                        )
                    )
                }
            }
        }

        // Full-Body or Ethnic looks (dresses, kurtas, suits)
        val anchorSingles = (fullBodies + ethnics).sortedByDescending { scoreItemContext(it) }.take(6)
        for (anchor in anchorSingles) {
            val pickedItems = mutableListOf(anchor)
            if (anchor.category == "ETHNIC" && bottoms.isNotEmpty()) {
                val neutralBottom = bottoms.maxByOrNull {
                    (if (OnDeviceColorUtils.isNeutralColor(it.primaryColor, it.colorHex)) 20 else 0) + scoreItemContext(it)
                }
                if (neutralBottom != null) pickedItems.add(neutralBottom)
            }
            if (footwear.isNotEmpty()) {
                val shoe = footwear.maxByOrNull {
                    scoreItemContext(it) + formalityPairBonus(anchor.formality, it.formality)
                }
                if (shoe != null) pickedItems.add(shoe)
            }
            if (accessories.isNotEmpty()) {
                accessories.maxByOrNull { scoreItemContext(it) }?.let { pickedItems.add(it) }
            }
            if (pickedItems.size >= 2) {
                val ids = pickedItems.map { it.id }.distinct()
                val comboSet = ids.toSet()
                if (recentExactComboSets.none { it == comboSet } && dislikedCombos.none { it == comboSet }) {
                    val colorScore = OnDeviceColorUtils.scoreOutfitColors(
                        colorsAndHexes = pickedItems.map { it.primaryColor to it.colorHex },
                        bestColors = profile.bestColors,
                        avoidColors = profile.colorsToAvoid
                    )
                    val repeatPenalty = if (comboSet in shownSet) -90 else 0
                    val jitter = rng?.nextInt(0, 14) ?: 0
                    candidates.add(
                        ScoredCandidate(
                            itemIds = ids,
                            items = pickedItems,
                            score = scoreItemContext(anchor) * 2 + colorScore + repeatPenalty + jitter,
                            weatherNote = buildWeatherNote(weather, pickedItems, isCool, isHot, isRainy),
                            colorReason = buildProfileColorReason(profile, pickedItems, occasion),
                            heroId = anchor.id
                        )
                    )
                }
            }
        }

        // Small closet / cooldown-heavy fallback: pair highest scoring items from distinct categories
        if (candidates.isEmpty() && eligibleItems.size >= 2) {
            val sorted = eligibleItems.sortedByDescending { scoreItemContext(it) }
            val fallbackItems = sorted.distinctBy { it.category.uppercase() }.take(minOf(4, sorted.size))
            candidates.add(
                ScoredCandidate(
                    itemIds = fallbackItems.map { it.id },
                    items = fallbackItems,
                    score = 50,
                    weatherNote = buildWeatherNote(weather, fallbackItems, isCool, isHot, isRainy),
                    colorReason = buildProfileColorReason(profile, fallbackItems, occasion),
                    heroId = fallbackItems.first().id
                )
            )
        }

        // Pick top N diverse outfits (avoiding duplicate hero items & duplicate sets)
        val sortedCandidates = candidates.sortedByDescending { it.score }
        val selected = mutableListOf<ScoredCandidate>()
        val usedHeroes = mutableSetOf<String>()
        val usedSets = mutableSetOf<Set<String>>()

        for (cand in sortedCandidates) {
            if (selected.size >= outfitCount) break
            val set = cand.itemIds.toSet()
            if (set in usedSets) continue
            if (cand.heroId in usedHeroes && sortedCandidates.count { it.heroId !in usedHeroes } > 0) continue
            selected.add(cand)
            usedHeroes.add(cand.heroId)
            usedSets.add(set)
        }
        // Fill remaining slots if closet is small
        if (selected.size < outfitCount) {
            for (cand in sortedCandidates) {
                if (selected.size >= outfitCount) break
                val set = cand.itemIds.toSet()
                if (set !in usedSets) {
                    selected.add(cand)
                    usedSets.add(set)
                }
            }
        }

        val dtos = selected.mapIndexed { idx, cand ->
            GeneratedOutfitDto(
                title = buildOutfitTitle(idx, cand.items, occasion),
                itemIds = cand.itemIds,
                stylingNotes = buildStylingTip(cand.items, isCool, isHot, profile),
                bodyAndSkinMatchReason = cand.colorReason,
                weatherMatchNote = cand.weatherNote
            )
        }
        return OutfitGenerationResponse(outfits = dtos)
    }

    private fun formalityScore(occasion: String, itemFormality: String): Int {
        val occ = occasion.lowercase()
        val f = itemFormality.uppercase()
        return when {
            "formal" in occ || "interview" in occ || "presentation" in occ -> when (f) {
                "FORMAL" -> 28
                "SMART_CASUAL" -> 18
                "COLLEGE_DAILY" -> 6
                "ATHLETIC", "CASUAL" -> -16
                else -> 0
            }
            "gym" in occ || "sport" in occ -> when (f) {
                "ATHLETIC" -> 30
                "CASUAL" -> 12
                "FORMAL", "FESTIVE" -> -24
                else -> -6
            }
            "festive" in occ || "traditional" in occ -> when (f) {
                "FESTIVE" -> 30
                "SMART_CASUAL", "PARTY" -> 10
                "ATHLETIC" -> -22
                else -> 0
            }
            "date" in occ || "party" in occ -> when (f) {
                "PARTY", "SMART_CASUAL" -> 24
                "CASUAL", "COLLEGE_DAILY" -> 10
                "ATHLETIC" -> -18
                else -> 4
            }
            "college" in occ -> when (f) {
                "COLLEGE_DAILY", "CASUAL" -> 22
                "SMART_CASUAL" -> 16
                "FORMAL" -> -6
                else -> 4
            }
            else -> when (f) {
                "CASUAL", "COLLEGE_DAILY", "SMART_CASUAL" -> 16
                else -> 4
            }
        }
    }

    private fun formalityPairBonus(a: String, b: String): Int {
        if (a == b) return 12
        val set = setOf(a.uppercase(), b.uppercase())
        if (set.contains("ATHLETIC") && set.contains("FORMAL")) return -26
        if (set.contains("FESTIVE") && set.contains("ATHLETIC")) return -24
        if (set.contains("SMART_CASUAL") && (set.contains("COLLEGE_DAILY") || set.contains("CASUAL") || set.contains("FORMAL"))) return 8
        return 0
    }

    private fun buildWeatherNote(
        weather: WeatherCacheEntity?,
        items: List<ClothingItemEntity>,
        isCool: Boolean,
        isHot: Boolean,
        isRainy: Boolean
    ): String {
        val tempStr = weather?.let { "${it.currentTempC.roundToInt()}°C ${it.conditionLabel}" } ?: "Local weather"
        val hasOuter = items.any { it.category == "OUTERWEAR" }
        return when {
            isRainy -> "$tempStr • Rain-smart mix"
            isCool && hasOuter -> "$tempStr • Warm layered protection"
            isCool -> "$tempStr • Balanced cooler-weather weight"
            isHot -> "$tempStr • Breathable warm-weather picks"
            else -> "$tempStr • All-day comfort match"
        }
    }

    private fun buildProfileColorReason(
        profile: UserProfileEntity,
        items: List<ClothingItemEntity>,
        occasion: String
    ): String {
        val colors = items.map { it.primaryColor }.distinct().take(3)
        val bestHits = colors.filter { c ->
            profile.bestColors.any { best -> c.equals(best, true) || best.contains(c, true) }
        }
        val undertone = profile.skinUndertone.ifBlank { "Neutral" }
        val paletteTag = profile.seasonalPalette.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return if (bestHits.isNotEmpty()) {
            val verb = if (bestHits.size == 1) "flatters" else "flatter"
            "${bestHits.joinToString(" & ")} directly $verb your $undertone undertone$paletteTag while keeping contrast sharp for $occasion."
        } else {
            "${colors.joinToString(" + ")} create a balanced 3-color palette suited to your $undertone$paletteTag tone and $occasion vibe."
        }
    }

    private fun buildOutfitTitle(index: Int, items: List<ClothingItemEntity>, occasion: String): String {
        val hero = items.firstOrNull { it.category in listOf("TOP", "FULL_BODY", "ETHNIC") } ?: items.first()
        val outer = items.firstOrNull { it.category == "OUTERWEAR" }
        val bottom = items.firstOrNull { it.category == "BOTTOM" }
        return when {
            outer != null -> "${outer.primaryColor} Layered ${hero.subCategory}"
            index == 0 && bottom != null -> "${hero.primaryColor} & ${bottom.primaryColor} Standard"
            index == 1 -> "Clean ${occasion.substringBefore('/').trim()} Rotation"
            else -> "${hero.primaryColor} Contrast Combo"
        }.take(34)
    }

    private fun buildStylingTip(
        items: List<ClothingItemEntity>,
        isCool: Boolean,
        isHot: Boolean,
        profile: UserProfileEntity = UserProfileEntity()
    ): String {
        val top = items.firstOrNull { it.category == "TOP" }
        val outer = items.firstOrNull { it.category == "OUTERWEAR" }
        val shoe = items.firstOrNull { it.category == "FOOTWEAR" }
        val faceCue = when (profile.faceShape) {
            "Round" -> " Unbutton the collar or wear an open neckline to sharpen facial length."
            "Square" -> " Soften angular lines with an unbuttoned knit or relaxed collar."
            "Oblong" -> " A crisp crew collar or layered overshirt balances vertical proportions."
            else -> ""
        }
        return buildString {
            when {
                outer != null -> append("Leave the ${outer.subCategory.lowercase()} open over your ${top?.subCategory?.lowercase() ?: "base"} for easy proportion framing.")
                isHot -> append("Keep sleeves neatly rolled or cuffs relaxed for airflow and an effortless drape.")
                isCool -> append("Clean half-tuck or structured drape keeps this cool-weather pairing sharp.")
                else -> append("Match belt or watch hardware to your ${shoe?.subCategory?.lowercase() ?: "footwear"} for a pulled-together finish.")
            }
            append(faceCue)
        }
    }
}
