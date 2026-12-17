package com.fitvault.app

import com.fitvault.app.data.local.db.ClothingItemEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ClothingItemSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `ClothingItemEntity round-trips through kotlinx serialization for backup`() {
        val original = ClothingItemEntity(
            id = "item-1",
            originalImagePath = "/files/wardrobe/item-1_orig.jpg",
            cutoutImagePath = "/files/wardrobe/item-1_cutout.webp",
            name = "Olive Overshirt",
            category = "TOP",
            subCategory = "Overshirt",
            primaryColor = "Olive",
            secondaryColors = listOf("Black"),
            colorHex = "#556B2F",
            pattern = "Solid",
            fabricWeight = "ALL_SEASON",
            formality = "SMART_CASUAL",
            fit = "Relaxed",
            styleTags = listOf("layering", "earthy"),
            availabilityStatus = "CLEAN",
            wearCount = 3,
            lastWornTimestamp = 1_760_000_000_000L,
            createdAt = 1_750_000_000_000L
        )

        val encoded = json.encodeToString(listOf(original))
        val decoded = json.decodeFromString<List<ClothingItemEntity>>(encoded)
        assertEquals(listOf(original), decoded)
    }
}
