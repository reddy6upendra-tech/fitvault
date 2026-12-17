package com.fitvault.app.domain.engine

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.CooldownRuleEntity
import com.fitvault.app.data.local.db.WearLogEntity
import com.fitvault.app.domain.model.CooldownStatus
import com.fitvault.app.domain.model.WardrobeFilterResult
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class WardrobeFilterEngine {

    fun filterForOutfitGeneration(
        allItems: List<ClothingItemEntity>,
        rules: List<CooldownRuleEntity>,
        wearLogs: List<WearLogEntity>,
        referenceTimeMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long,
        includeCooldownItems: Boolean = false
    ): WardrobeFilterResult {
        val ruleMap = buildRuleMap(rules)
        val exactComboCooldownDays = ruleMap[CooldownRuleEntity.EXACT_OUTFIT_COMBO] ?: 21

        val statuses = computeCooldownStatuses(
            allItems = allItems,
            ruleMap = ruleMap,
            referenceTimeMillis = referenceTimeMillis
        )

        val cleanStatuses = statuses.filter { it.isClean }
        val eligible = if (includeCooldownItems) {
            cleanStatuses.map { it.item }
        } else {
            cleanStatuses.filter { it.isEligible }.map { it.item }
        }

        val minEpochDay = todayEpochDay - exactComboCooldownDays.toLong()
        val recentCombos = wearLogs
            .filter { it.dateEpochDay >= minEpochDay && it.itemIds.isNotEmpty() }
            .map { it.itemIds.toSet() }
            .distinct()

        return WardrobeFilterResult(
            eligibleItems = eligible,
            cleanTotalCount = cleanStatuses.size,
            cooldownStatuses = statuses,
            recentExactComboSets = recentCombos,
            exactComboCooldownDays = exactComboCooldownDays
        )
    }

    fun computeCooldownStatuses(
        allItems: List<ClothingItemEntity>,
        rules: List<CooldownRuleEntity>,
        referenceTimeMillis: Long = System.currentTimeMillis()
    ): List<CooldownStatus> = computeCooldownStatuses(
        allItems = allItems,
        ruleMap = buildRuleMap(rules),
        referenceTimeMillis = referenceTimeMillis
    )

    private fun computeCooldownStatuses(
        allItems: List<ClothingItemEntity>,
        ruleMap: Map<String, Int>,
        referenceTimeMillis: Long
    ): List<CooldownStatus> {
        return allItems.map { item ->
            val isClean = item.availabilityStatus == "CLEAN"
            val cooldownDays = cooldownDaysForCategory(item.category, ruleMap)
            val lastWorn = item.lastWornTimestamp
            val daysRemaining = if (lastWorn == null || cooldownDays <= 0) {
                0
            } else {
                val zone = ZoneId.systemDefault()
                val lastDate = Instant.ofEpochMilli(lastWorn).atZone(zone).toLocalDate()
                val refDate = Instant.ofEpochMilli(referenceTimeMillis).atZone(zone).toLocalDate()
                val elapsedDays = ChronoUnit.DAYS.between(lastDate, refDate).toInt().coerceAtLeast(0)
                (cooldownDays - elapsedDays).coerceAtLeast(0)
            }
            CooldownStatus(
                item = item,
                isClean = isClean,
                isEligible = isClean && daysRemaining == 0,
                daysRemaining = daysRemaining,
                cooldownDaysForCategory = cooldownDays
            )
        }
    }

    fun isExactComboRecentlyWorn(
        candidateItemIds: List<String>,
        recentComboSets: List<Set<String>>
    ): Boolean {
        val candidateSet = candidateItemIds.filter { it.isNotBlank() }.toSet()
        if (candidateSet.isEmpty()) return false
        return recentComboSets.any { it == candidateSet }
    }

    private fun cooldownDaysForCategory(category: String, ruleMap: Map<String, Int>): Int {
        return when (category.uppercase()) {
            "FULL_BODY" -> ruleMap["FULL_BODY"] ?: ruleMap["TOP"] ?: 7
            else -> ruleMap[category.uppercase()] ?: 0
        }
    }

    private fun buildRuleMap(rules: List<CooldownRuleEntity>): Map<String, Int> {
        val defaults = CooldownRuleEntity.defaultRules().associate { it.category to it.cooldownDays }.toMutableMap()
        rules.forEach { defaults[it.category.uppercase()] = it.cooldownDays.coerceAtLeast(0) }
        return defaults
    }
}
