package com.fitvault.app

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.domain.engine.OfflineGapEngine
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineGapEngineTest {

    private fun sampleItem(id: String, cat: String, sub: String, color: String): ClothingItemEntity =
        ClothingItemEntity(
            id = id,
            originalImagePath = "",
            cutoutImagePath = "",
            name = "$color $sub",
            category = cat,
            subCategory = sub,
            primaryColor = color,
            secondaryColors = emptyList(),
            colorHex = "#111111",
            pattern = "Solid",
            fabricWeight = "ALL_SEASON",
            formality = "CASUAL",
            fit = "Regular",
            styleTags = emptyList()
        )

    @Test
    fun `analyzes gaps offline and suggests missing essentials`() {
        val engine = OfflineGapEngine()
        val profile = UserProfileEntity(
            bestColors = listOf("Olive", "Navy"),
            targetAesthetics = listOf("Minimalist")
        )
        val items = listOf(
            sampleItem("t1", "TOP", "T-Shirt", "White"),
            sampleItem("t2", "TOP", "T-Shirt", "Black"),
            sampleItem("b1", "BOTTOM", "Cargo Pants", "Khaki")
        )

        val recs = engine.analyzeGaps(profile, items, occasion = "College Daily", focusMode = "ALL")
        assertTrue(recs.isNotEmpty())
        assertTrue(recs.all { it.unlocksNewOutfitsCount >= 1 && it.searchQuery.isNotBlank() })
    }

    @Test
    fun `accessories focus mode returns only accessory recommendations`() {
        val engine = OfflineGapEngine()
        val profile = UserProfileEntity(bestColors = listOf("Olive"))
        val items = listOf(sampleItem("t1", "TOP", "T-Shirt", "White"))

        val recs = engine.analyzeGaps(profile, items, focusMode = "ACCESSORIES")
        assertTrue(recs.isNotEmpty())
        assertTrue(recs.all { it.category == "ACCESSORY" })
    }
}
