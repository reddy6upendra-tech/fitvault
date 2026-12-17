package com.fitvault.app

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.domain.engine.OfflineTripPackingEngine
import com.fitvault.app.domain.model.TripDayPlan
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineTripPackingEngineTest {

    private fun item(id: String, cat: String, sub: String, color: String, weight: String = "ALL_SEASON") =
        ClothingItemEntity(
            id = id,
            originalImagePath = "",
            cutoutImagePath = "",
            name = "$color $sub",
            category = cat,
            subCategory = sub,
            primaryColor = color,
            secondaryColors = emptyList(),
            colorHex = "#222222",
            pattern = "Solid",
            fabricWeight = weight,
            formality = "CASUAL",
            fit = "Regular",
            styleTags = emptyList()
        )

    @Test
    fun `builds multi-day capsule plan offline with schedule for every day`() {
        val engine = OfflineTripPackingEngine()
        val items = listOf(
            item("t1", "TOP", "T-Shirt", "White", "LIGHT_SUMMER"),
            item("t2", "TOP", "Polo", "Navy", "ALL_SEASON"),
            item("t3", "TOP", "Oxford Shirt", "Olive", "ALL_SEASON"),
            item("b1", "BOTTOM", "Jeans", "Indigo"),
            item("b2", "BOTTOM", "Chinos", "Beige"),
            item("s1", "FOOTWEAR", "Sneakers", "White")
        )
        val plan = engine.buildPackingPlan(
            destination = "Goa",
            days = 4,
            weatherSummary = "31°C Sunny & Humid",
            occasions = listOf("Beach", "Dinner"),
            items = items,
            profile = UserProfileEntity()
        )

        val schedule = Json.decodeFromString<List<TripDayPlan>>(plan.dayScheduleJson)
        assertEquals(4, schedule.size)
        assertTrue(plan.packingItemIds.isNotEmpty())
        assertTrue(plan.packingTips.isNotBlank())
    }
}
