package com.fitvault.app

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.CooldownRuleEntity
import com.fitvault.app.data.local.db.WearLogEntity
import com.fitvault.app.domain.engine.WardrobeFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class WardrobeFilterEngineTest {

    private val engine = WardrobeFilterEngine()
    private val baseTime = 1_760_000_000_000L
    private val todayEpochDay = 20400L

    private fun item(
        id: String,
        category: String,
        status: String = "CLEAN",
        daysAgoWorn: Long? = null
    ) = ClothingItemEntity(
        id = id,
        originalImagePath = "/tmp/$id.jpg",
        cutoutImagePath = "/tmp/$id.png",
        name = "Item $id",
        category = category,
        subCategory = category,
        primaryColor = "Black",
        secondaryColors = emptyList(),
        colorHex = "#000000",
        pattern = "Solid",
        fabricWeight = "ALL_SEASON",
        formality = "CASUAL",
        fit = "Regular",
        styleTags = emptyList(),
        availabilityStatus = status,
        lastWornTimestamp = daysAgoWorn?.let { baseTime - TimeUnit.DAYS.toMillis(it) }
    )

    @Test
    fun `respects per-category cooldown days and laundry status`() {
        val items = listOf(
            item("top_recent", "TOP", daysAgoWorn = 2),       // TOP cooldown=7 -> excluded (5d left)
            item("top_ready", "TOP", daysAgoWorn = 8),        // TOP cooldown=7 -> eligible
            item("bottom_recent", "BOTTOM", daysAgoWorn = 1), // BOTTOM cooldown=3 -> excluded (2d left)
            item("bottom_ready", "BOTTOM", daysAgoWorn = 3),  // BOTTOM cooldown=3 -> eligible
            item("shoes_daily", "FOOTWEAR", daysAgoWorn = 0), // FOOTWEAR cooldown=0 -> eligible
            item("top_laundry", "TOP", status = "IN_LAUNDRY", daysAgoWorn = 20) // dirty -> excluded
        )

        val result = engine.filterForOutfitGeneration(
            allItems = items,
            rules = CooldownRuleEntity.defaultRules(),
            wearLogs = emptyList(),
            referenceTimeMillis = baseTime,
            todayEpochDay = todayEpochDay,
            includeCooldownItems = false
        )

        val eligibleIds = result.eligibleItems.map { it.id }.toSet()
        assertEquals(setOf("top_ready", "bottom_ready", "shoes_daily"), eligibleIds)
        assertEquals(5, result.cleanTotalCount)
    }

    @Test
    fun `includeCooldownItems includes clean items on cooldown but never laundry items`() {
        val items = listOf(
            item("top_recent", "TOP", daysAgoWorn = 1),
            item("top_laundry", "TOP", status = "IN_LAUNDRY", daysAgoWorn = 30)
        )

        val result = engine.filterForOutfitGeneration(
            allItems = items,
            rules = CooldownRuleEntity.defaultRules(),
            wearLogs = emptyList(),
            referenceTimeMillis = baseTime,
            todayEpochDay = todayEpochDay,
            includeCooldownItems = true
        )

        assertEquals(listOf("top_recent"), result.eligibleItems.map { it.id })
    }

    @Test
    fun `detects exact outfit combo repeats within 21 days and allows older combos`() {
        val items = listOf(
            item("t1", "TOP"),
            item("b1", "BOTTOM"),
            item("s1", "FOOTWEAR")
        )
        val logs = listOf(
            WearLogEntity(
                id = "log1",
                dateEpochDay = todayEpochDay - 10L,
                itemIds = listOf("t1", "b1", "s1"),
                occasion = "College Daily"
            ),
            WearLogEntity(
                id = "log2",
                dateEpochDay = todayEpochDay - 25L,
                itemIds = listOf("t1", "b1"),
                occasion = "Hangout"
            )
        )

        val result = engine.filterForOutfitGeneration(
            allItems = items,
            rules = CooldownRuleEntity.defaultRules(),
            wearLogs = logs,
            referenceTimeMillis = baseTime,
            todayEpochDay = todayEpochDay
        )

        assertTrue(engine.isExactComboRecentlyWorn(listOf("s1", "t1", "b1"), result.recentExactComboSets))
        assertFalse(engine.isExactComboRecentlyWorn(listOf("t1", "b1"), result.recentExactComboSets))
    }

    @Test
    fun `identifies items unlocking tomorrow`() {
        val items = listOf(
            item("top_tmrw", "TOP", daysAgoWorn = 6), // 7 - 6 = 1 day remaining
            item("top_later", "TOP", daysAgoWorn = 3)
        )
        val statuses = engine.computeCooldownStatuses(items, CooldownRuleEntity.defaultRules(), baseTime)
        assertTrue(statuses.first { it.item.id == "top_tmrw" }.unlocksTomorrow)
        assertFalse(statuses.first { it.item.id == "top_later" }.unlocksTomorrow)
    }

    @Test
    fun `calendar-day cooldown unlocks next morning even when worn late at night`() {
        val zone = java.time.ZoneId.systemDefault()
        val lastNight = java.time.LocalDate.of(2026, 6, 10)
            .atTime(22, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val thisMorning = java.time.LocalDate.of(2026, 6, 11)
            .atTime(8, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val shirt = item("t1", "TOP").copy(lastWornTimestamp = lastNight)
        val rules = listOf(CooldownRuleEntity("TOP", 1))
        val statuses = engine.computeCooldownStatuses(listOf(shirt), rules, thisMorning)
        assertEquals(0, statuses.first().daysRemaining)
        assertTrue(statuses.first().isEligible)
    }
}
