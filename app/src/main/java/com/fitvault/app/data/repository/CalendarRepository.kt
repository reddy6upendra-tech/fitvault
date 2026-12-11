package com.fitvault.app.data.repository

import com.fitvault.app.data.local.db.ClothingItemDao
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.CooldownRuleEntity
import com.fitvault.app.data.local.db.WearLogDao
import com.fitvault.app.data.local.db.WearLogEntity
import com.fitvault.app.domain.engine.WardrobeFilterEngine
import com.fitvault.app.domain.model.PendingLaundryBanner
import com.fitvault.app.domain.model.WardrobeStats
import com.fitvault.app.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class CalendarRepository(
    private val wearLogDao: WearLogDao,
    private val clothingItemDao: ClothingItemDao,
    private val filterEngine: WardrobeFilterEngine
) {
    private val _pendingLaundryBanner = MutableStateFlow<PendingLaundryBanner?>(null)
    val pendingLaundryBanner: StateFlow<PendingLaundryBanner?> = _pendingLaundryBanner.asStateFlow()

    fun setPendingLaundryBanner(banner: PendingLaundryBanner?) {
        _pendingLaundryBanner.value = banner
    }

    fun clearPendingLaundryBanner() {
        _pendingLaundryBanner.value = null
    }
    fun observeWearLogs(): Flow<List<WearLogEntity>> = wearLogDao.observeAll()

    fun observeLogsForDay(epochDay: Long): Flow<List<WearLogEntity>> = wearLogDao.observeForDay(epochDay)

    suspend fun logWear(
        dateEpochDay: Long,
        itemIds: List<String>,
        occasion: String,
        outfitId: String? = null,
        weatherSummary: String? = null,
        notes: String? = null
    ) {
        val cleanIds = itemIds.distinct()
        if (cleanIds.isEmpty()) return
        val log = WearLogEntity(
            id = UUID.randomUUID().toString(),
            dateEpochDay = dateEpochDay,
            outfitId = outfitId,
            itemIds = cleanIds,
            occasion = occasion,
            weatherSummary = weatherSummary,
            notes = notes
        )
        wearLogDao.upsert(log)
        val wornTimestamp = if (dateEpochDay == DateUtils.todayEpochDay()) {
            System.currentTimeMillis()
        } else {
            LocalDate.ofEpochDay(dateEpochDay)
                .atTime(12, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }
        clothingItemDao.markItemsWornOnDate(cleanIds, wornTimestamp)
    }

    suspend fun deleteLog(logId: String) {
        wearLogDao.deleteById(logId)
    }

    fun computeStats(
        items: List<ClothingItemEntity>,
        logs: List<WearLogEntity>,
        rules: List<CooldownRuleEntity>
    ): WardrobeStats {
        val statuses = filterEngine.computeCooldownStatuses(items, rules)
        return WardrobeStats(
            totalItems = items.size,
            cleanItemsCount = items.count { it.availabilityStatus == "CLEAN" },
            laundryCount = items.count { it.availabilityStatus == "IN_LAUNDRY" },
            currentStreakDays = DateUtils.calculateWearStreakDays(logs.map { it.dateEpochDay }),
            mostWornItem = items.filter { it.wearCount > 0 }.maxByOrNull { it.wearCount },
            neverWornCount = items.count { it.wearCount == 0 },
            unlocksTomorrowCount = statuses.count { it.unlocksTomorrow }
        )
    }
}
