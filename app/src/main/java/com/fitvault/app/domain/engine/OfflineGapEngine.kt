package com.fitvault.app.domain.engine

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.ShoppingRecommendationEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import java.util.UUID

class OfflineGapEngine {

    private data class GapCandidate(
        val title: String,
        val category: String,
        val colorAndFitAdvice: String,
        val whyItFitsUser: String,
        val pairsWithIds: List<String>,
        val unlocksCount: Int,
        val searchQuery: String
    )

    fun analyzeGaps(
        profile: UserProfileEntity,
        items: List<ClothingItemEntity>,
        occasion: String = "Everyday / Versatile",
        focusMode: String = "ALL"
    ): List<ShoppingRecommendationEntity> {
        val byCat = items.groupBy { it.category.uppercase() }
        val tops = byCat["TOP"].orEmpty()
        val bottoms = byCat["BOTTOM"].orEmpty()
        val outerwear = byCat["OUTERWEAR"].orEmpty()
        val footwear = byCat["FOOTWEAR"].orEmpty()
        val accessories = byCat["ACCESSORY"].orEmpty()
        val ethnics = byCat["ETHNIC"].orEmpty()

        val bestAccent = profile.bestColors.firstOrNull {
            !OnDeviceColorUtils.isNeutralColor(it, "")
        } ?: "Olive"
        val secondAccent = profile.bestColors.drop(1).firstOrNull {
            !OnDeviceColorUtils.isNeutralColor(it, "")
        } ?: "Navy"
        val fitHint = profile.fitPreference.ifBlank { "Regular" }
        val budgetRange = "${profile.currencySymbol}${profile.budgetMin}–${profile.currencySymbol}${profile.budgetMax}"
        val aesthetic = profile.targetAesthetics.firstOrNull() ?: "Smart Casual"
        val occasionLower = occasion.lowercase()

        val candidates = mutableListOf<GapCandidate>()

        val includeClothes = focusMode != "ACCESSORIES"
        val includeAccessories = focusMode != "CLOTHES"

        if (includeClothes) {
            // 1. Neutral Trousers / Chinos (if lacking smart-casual bottoms)
            val hasSmartBottom = bottoms.any {
                it.formality in setOf("SMART_CASUAL", "FORMAL") ||
                    it.subCategory.contains("trouser", true) ||
                    it.subCategory.contains("chino", true)
            }
            if (!hasSmartBottom) {
                val pairs = tops.take(8).map { it.id }
                candidates += GapCandidate(
                    title = "Charcoal or Beige Pleated Chinos",
                    category = "BOTTOM",
                    colorAndFitAdvice = "Tailored $fitHint fit in Charcoal or Warm Beige to anchor bright and neutral tops.",
                    whyItFitsUser = "Bridges casual tees and formal shirts for $occasion while complementing your ${profile.skinUndertone.ifBlank { "natural" }} undertone.",
                    pairsWithIds = pairs,
                    unlocksCount = (tops.size.coerceAtLeast(1) * 2).coerceAtLeast(3),
                    searchQuery = "${profile.styleGender} tailored chinos $fitHint fit"
                )
            }

            // 2. Dark Straight / Relaxed Denim (if no dark jeans)
            val hasDarkDenim = bottoms.any {
                (it.subCategory.contains("jean", true) || it.subCategory.contains("denim", true)) &&
                    it.primaryColor.lowercase() in setOf("navy", "indigo", "black", "charcoal", "dark blue")
            }
            if (!hasDarkDenim) {
                val pairs = (tops + outerwear).take(8).map { it.id }
                candidates += GapCandidate(
                    title = "Dark Indigo Straight Denim",
                    category = "BOTTOM",
                    colorAndFitAdvice = "Clean dark indigo wash, $fitHint cut — zero distressing for maximum versatility.",
                    whyItFitsUser = "Pairs effortlessly with your $aesthetic rotation and elevates everyday tops.",
                    pairsWithIds = pairs,
                    unlocksCount = (tops.size.coerceAtLeast(2) * 2),
                    searchQuery = "dark indigo straight jeans $fitHint"
                )
            }

            // 3. Crisp Neutral Overshirt / Layering Jacket
            val hasLightLayer = outerwear.any { it.fabricWeight != "HEAVY_WINTER" }
            if (!hasLightLayer) {
                val pairs = (tops.take(4) + bottoms.take(4)).map { it.id }
                candidates += GapCandidate(
                    title = "$bestAccent Textured Overshirt",
                    category = "OUTERWEAR",
                    colorAndFitAdvice = "All-season cotton twill in $bestAccent ($fitHint fit) to layer over tees and shirts.",
                    whyItFitsUser = "Pulls from your power color palette ($bestAccent) and multiplies every basic top + bottom combo.",
                    pairsWithIds = pairs,
                    unlocksCount = (tops.size.coerceAtLeast(2) * bottoms.size.coerceAtLeast(1)).coerceAtMost(14).coerceAtLeast(4),
                    searchQuery = "$bestAccent cotton overshirt jacket"
                )
            }

            // 4. Clean White / Off-White Minimalist Sneakers
            val hasCleanSneakers = footwear.any {
                it.primaryColor.lowercase() in setOf("white", "off-white", "cream") &&
                    it.subCategory.contains("sneaker", true)
            }
            if (!hasCleanSneakers) {
                val pairs = (tops.take(4) + bottoms.take(4)).map { it.id }
                candidates += GapCandidate(
                    title = "Minimalist Off-White Leather Sneakers",
                    category = "FOOTWEAR",
                    colorAndFitAdvice = "Low-profile off-white or cream leather with clean tonal stitching.",
                    whyItFitsUser = "Single highest-ROI footwear upgrade — works across $occasion and $aesthetic looks.",
                    pairsWithIds = pairs,
                    unlocksCount = (tops.size.coerceAtLeast(2) * bottoms.size.coerceAtLeast(1)).coerceAtMost(16).coerceAtLeast(4),
                    searchQuery = "minimalist off white leather sneakers"
                )
            }

            // 5. Smart-Casual Loafers / Dress Shoes if formal/date/interview occasion or missing formal shoes
            val hasSmartShoes = footwear.any { it.formality in setOf("SMART_CASUAL", "FORMAL") }
            if (!hasSmartShoes && ("formal" in occasionLower || "date" in occasionLower || "interview" in occasionLower || "office" in occasionLower || footwear.size <= 1)) {
                val pairs = bottoms.take(6).map { it.id }
                candidates += GapCandidate(
                    title = "Espresso Brown Leather Loafers",
                    category = "FOOTWEAR",
                    colorAndFitAdvice = "Rich espresso or tan leather — instantly upgrades chinos, denim, and ethnic wear.",
                    whyItFitsUser = "Unlocks sharp $occasion outfits without needing a full suit.",
                    pairsWithIds = pairs,
                    unlocksCount = (bottoms.size.coerceAtLeast(2) * 2).coerceAtLeast(3),
                    searchQuery = "brown leather loafers smart casual"
                )
            }

            // 6. Signature Accent Polo / Knit Top
            val hasPowerColorTop = tops.any { top ->
                profile.bestColors.any { best -> top.primaryColor.equals(best, ignoreCase = true) }
            }
            if (!hasPowerColorTop || tops.size < 4) {
                val pairs = bottoms.take(6).map { it.id }
                candidates += GapCandidate(
                    title = "$secondAccent Knit Polo or Oxford Shirt",
                    category = "TOP",
                    colorAndFitAdvice = "$fitHint silhouette in $secondAccent to frame your face and brighten neutral bottoms.",
                    whyItFitsUser = "Tailored to your $aesthetic taste and fills a high-impact top slot in your best color family.",
                    pairsWithIds = pairs,
                    unlocksCount = (bottoms.size.coerceAtLeast(2) * 2).coerceAtLeast(3),
                    searchQuery = "$secondAccent knit polo shirt"
                )
            }

            // 7. Festive / Ethnic Anchor if occasion is festive
            if ("festive" in occasionLower || "ethnic" in occasionLower || "wedding" in occasionLower) {
                if (ethnics.isEmpty()) {
                    val pairs = (bottoms.take(3) + footwear.take(2)).map { it.id }
                    candidates += GapCandidate(
                        title = "$bestAccent Straight Kurta / Festive Tunic",
                        category = "ETHNIC",
                        colorAndFitAdvice = "Breathable cotton-silk in $bestAccent with subtle texture.",
                        whyItFitsUser = "Covers festive & traditional occasions while pairing with your existing neutral bottoms.",
                        pairsWithIds = pairs,
                        unlocksCount = bottoms.size.coerceAtLeast(2) + 2,
                        searchQuery = "$bestAccent straight kurta cotton silk"
                    )
                }
            }
        }

        if (includeAccessories) {
            val hasWatch = accessories.any { it.subCategory.contains("watch", true) || it.name.contains("watch", true) }
            if (!hasWatch) {
                candidates += GapCandidate(
                    title = "Classic Leather-Strap Analog Watch",
                    category = "ACCESSORY",
                    colorAndFitAdvice = "Slim 38–40mm dial with tan or black leather strap matching your shoe tones.",
                    whyItFitsUser = "Adds polish to every casual tee, oxford shirt, and $occasion outfit.",
                    pairsWithIds = (tops.take(4) + bottoms.take(2)).map { it.id },
                    unlocksCount = (tops.size.coerceAtLeast(3) + 2),
                    searchQuery = "minimalist leather strap analog watch"
                )
            }

            val hasBelt = accessories.any { it.subCategory.contains("belt", true) || it.name.contains("belt", true) }
            if (!hasBelt) {
                candidates += GapCandidate(
                    title = "Reversible Black/Brown Leather Belt",
                    category = "ACCESSORY",
                    colorAndFitAdvice = "Matte buckle with reversible black and dark brown leather.",
                    whyItFitsUser = "Essential proportion anchor for tucked shirts, chinos, and formal trousers.",
                    pairsWithIds = bottoms.take(6).map { it.id },
                    unlocksCount = bottoms.size.coerceAtLeast(2) + 2,
                    searchQuery = "reversible black brown leather belt"
                )
            }

            val hasSunglasses = accessories.any { it.subCategory.contains("glass", true) || it.name.contains("sunglass", true) }
            if (!hasSunglasses) {
                candidates += GapCandidate(
                    title = "Tortoiseshell or Matte Black Sunglasses",
                    category = "ACCESSORY",
                    colorAndFitAdvice = "Classic wayfarer or rounded frame balanced for ${profile.faceShape.ifBlank { "your" }} face shape.",
                    whyItFitsUser = "Elevates daytime & travel outfits effortlessly.",
                    pairsWithIds = (tops.take(3) + outerwear.take(2)).map { it.id },
                    unlocksCount = 4,
                    searchQuery = "classic tortoiseshell sunglasses"
                )
            }
        }

        val now = System.currentTimeMillis()
        return candidates
            .sortedByDescending { it.unlocksCount }
            .take(6)
            .map { c ->
                ShoppingRecommendationEntity(
                    id = UUID.randomUUID().toString(),
                    itemTitle = c.title,
                    category = c.category,
                    colorAndFitAdvice = c.colorAndFitAdvice,
                    whyItFitsUser = c.whyItFitsUser,
                    unlocksNewOutfitsCount = c.unlocksCount.coerceAtLeast(1),
                    pairsWithItemIds = c.pairsWithIds.distinct(),
                    estimatedPriceRange = budgetRange,
                    searchQuery = c.searchQuery,
                    isPurchased = false,
                    createdAt = now
                )
            }
    }
}
