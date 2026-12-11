package com.fitvault.app

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.domain.engine.ColorBalanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorBalanceCalculatorTest {

    private fun item(color: String, hex: String) = ClothingItemEntity(
        id = color,
        originalImagePath = "",
        cutoutImagePath = "",
        name = "$color Shirt",
        category = "TOP",
        subCategory = "Shirt",
        primaryColor = color,
        secondaryColors = emptyList(),
        colorHex = hex,
        pattern = "Solid",
        fabricWeight = "ALL_SEASON",
        formality = "CASUAL",
        fit = "Regular",
        styleTags = emptyList()
    )

    @Test
    fun `calculates color buckets, neutral percent, and undertone harmony`() {
        val items = listOf(
            item("Black", "#111111"),
            item("Black", "#111111"),
            item("White", "#FFFFFF"),
            item("Olive", "#556B2F")
        )
        val profile = UserProfileEntity(
            bestColors = listOf("Olive", "Cream", "Coral"),
            colorsToAvoid = listOf("Neon Yellow")
        )

        val summary = ColorBalanceCalculator.analyze(items, profile)
        assertEquals(3, summary.buckets.size)
        assertEquals("Black", summary.buckets.first().colorName)
        assertEquals(50, summary.buckets.first().percent)
        assertEquals(75, summary.neutralPercent)
        assertEquals(100, summary.undertoneMatchPercent)
        assertEquals(0, summary.avoidCount)
        assertTrue(summary.insightTip.contains("Cream"))
    }
}
