package com.fitvault.app.domain.engine

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import kotlin.math.roundToInt

data class ColorBucket(
    val colorName: String,
    val colorHex: String,
    val count: Int,
    val percent: Int
)

data class ColorBalanceSummary(
    val buckets: List<ColorBucket> = emptyList(),
    val neutralPercent: Int = 0,
    val undertoneMatchPercent: Int = 0,
    val avoidCount: Int = 0,
    val insightTip: String = ""
)

object ColorBalanceCalculator {
    private val neutralKeywords = setOf(
        "black", "white", "off-white", "cream", "ecru", "ivory",
        "grey", "gray", "charcoal", "navy", "beige", "khaki", "tan", "sand", "denim"
    )

    fun analyze(items: List<ClothingItemEntity>, profile: UserProfileEntity): ColorBalanceSummary {
        if (items.isEmpty()) return ColorBalanceSummary()

        val grouped = items.groupBy { item ->
            item.primaryColor.trim().ifBlank { "Neutral" }
                .replaceFirstChar { it.uppercase() }
        }

        val total = items.size.toFloat()
        val buckets = grouped.entries
            .sortedByDescending { it.value.size }
            .map { (name, group) ->
                val hex = group.firstOrNull { it.colorHex.startsWith("#") }?.colorHex ?: "#9CA3AF"
                ColorBucket(
                    colorName = name,
                    colorHex = hex,
                    count = group.size,
                    percent = ((group.size / total) * 100f).roundToInt().coerceAtLeast(1)
                )
            }

        val neutralCount = items.count { item ->
            val lower = item.primaryColor.lowercase()
            neutralKeywords.any { lower.contains(it) }
        }
        val neutralPercent = ((neutralCount / total) * 100f).roundToInt()

        val bestLower = profile.bestColors.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        val avoidLower = profile.colorsToAvoid.map { it.trim().lowercase() }.filter { it.isNotBlank() }

        val avoidCount = items.count { item ->
            val lower = item.primaryColor.trim().lowercase()
            lower.isNotBlank() && avoidLower.any { a -> lower.contains(a) || a.contains(lower) }
        }

        val matchCount = if (bestLower.isEmpty()) {
            items.size - avoidCount
        } else {
            items.count { item ->
                val lower = item.primaryColor.trim().lowercase()
                val matchesBest = lower.isNotBlank() && bestLower.any { b -> lower.contains(b) || b.contains(lower) }
                val isNeutral = neutralKeywords.any { lower.contains(it) }
                matchesBest || isNeutral
            }
        }
        val undertoneMatchPercent = ((matchCount / total) * 100f).roundToInt()

        val suggestedAccents = profile.bestColors.filterNot { best ->
            items.any { it.primaryColor.lowercase().contains(best.lowercase()) }
        }.take(3)

        val insightTip = when {
            neutralPercent >= 75 && suggestedAccents.isNotEmpty() ->
                "$neutralPercent% neutrals — add ${suggestedAccents.joinToString(", ")} to brighten outfits."
            avoidCount > 0 ->
                "$avoidCount item(s) fall outside your best undertone colors — balance them with ${profile.bestColors.take(2).joinToString(" or ").ifBlank { "neutrals" }}."
            suggestedAccents.isNotEmpty() ->
                "Strong base! Next high-impact accent colors for you: ${suggestedAccents.joinToString(", ")}."
            else ->
                "Well-balanced closet across ${buckets.size} colors ($undertoneMatchPercent% profile harmony)."
        }

        return ColorBalanceSummary(
            buckets = buckets,
            neutralPercent = neutralPercent,
            undertoneMatchPercent = undertoneMatchPercent,
            avoidCount = avoidCount,
            insightTip = insightTip
        )
    }
}
