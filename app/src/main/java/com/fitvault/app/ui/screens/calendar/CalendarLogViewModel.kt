package com.fitvault.app.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.data.local.db.WearLogEntity
import com.fitvault.app.data.repository.CalendarRepository
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.data.repository.ProfileRepository
import com.fitvault.app.data.repository.StylistRepository
import com.fitvault.app.domain.engine.WardrobeFilterEngine
import com.fitvault.app.domain.model.CooldownStatus
import com.fitvault.app.domain.model.WardrobeStats
import com.fitvault.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class PlannedDayFit(
    val epochDay: Long,
    val dayLabel: String,
    val dayOfMonth: Int,
    val monthValue: Int,
    val outfit: OutfitEntity?
)

data class CalendarDataSnapshot(
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedEpochDay: Long = DateUtils.todayEpochDay(),
    val allItems: List<ClothingItemEntity> = emptyList(),
    val itemsById: Map<String, ClothingItemEntity> = emptyMap(),
    val outfitsById: Map<String, OutfitEntity> = emptyMap(),
    val logsByDay: Map<Long, List<WearLogEntity>> = emptyMap(),
    val selectedDayLogs: List<WearLogEntity> = emptyList(),
    val cooldownItems: List<CooldownStatus> = emptyList(),
    val stats: WardrobeStats = WardrobeStats()
)

class CalendarLogViewModel(
    private val calendarRepository: CalendarRepository,
    private val closetRepository: ClosetRepository,
    private val stylistRepository: StylistRepository,
    private val profileRepository: ProfileRepository,
    private val filterEngine: WardrobeFilterEngine
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _selectedEpochDay = MutableStateFlow(DateUtils.todayEpochDay())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _weeklyPlan = MutableStateFlow<List<PlannedDayFit>>(emptyList())
    val weeklyPlan: StateFlow<List<PlannedDayFit>> = _weeklyPlan.asStateFlow()

    private val _isGeneratingWeek = MutableStateFlow(false)
    val isGeneratingWeek: StateFlow<Boolean> = _isGeneratingWeek.asStateFlow()

    val pendingLaundryBanner = calendarRepository.pendingLaundryBanner

    fun generateWeeklyPlan() {
        if (_isGeneratingWeek.value) return
        viewModelScope.launch {
            _isGeneratingWeek.value = true
            runCatching {
                val profile = profileRepository.getOrCreateProfile()
                val generated = runCatching {
                    stylistRepository.generateOutfits(
                        occasion = profile.weekdayOccasion.ifBlank { "College Daily" },
                        customPrompt = null,
                        includeCooldownItems = false,
                        outfitCount = 7,
                        clearPreviousUnpinned = false
                    )
                }.getOrElse {
                    stylistRepository.generateOutfits(
                        occasion = profile.weekdayOccasion.ifBlank { "College Daily" },
                        customPrompt = null,
                        includeCooldownItems = true,
                        outfitCount = 7,
                        clearPreviousUnpinned = false
                    )
                }
                val today = LocalDate.now()
                val plan = (0..6).map { offset ->
                    val date = today.plusDays(offset.toLong())
                    val label = date.dayOfWeek.name.take(3)
                    PlannedDayFit(
                        epochDay = date.toEpochDay(),
                        dayLabel = label,
                        dayOfMonth = date.dayOfMonth,
                        monthValue = date.monthValue,
                        outfit = generated.getOrNull(offset % generated.size.coerceAtLeast(1))
                    )
                }
                _weeklyPlan.value = plan
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Add more clean items to generate a 7-day plan."
            }
            _isGeneratingWeek.value = false
        }
    }

    fun logPlannedDay(dayFit: PlannedDayFit) {
        val outfit = dayFit.outfit ?: return
        viewModelScope.launch {
            calendarRepository.logWear(
                dateEpochDay = dayFit.epochDay,
                itemIds = outfit.itemIds,
                occasion = outfit.occasion,
                outfitId = outfit.id,
                notes = outfit.title
            )
            _statusMessage.value = "Logged ${outfit.title} for ${dayFit.dayLabel}!"
        }
    }

    fun movePendingLaundryItems() {
        val banner = pendingLaundryBanner.value ?: return
        viewModelScope.launch {
            closetRepository.setAvailabilityForIds(banner.itemIds, "IN_LAUNDRY")
            calendarRepository.clearPendingLaundryBanner()
            _statusMessage.value = "Moved worn item(s) to Laundry."
        }
    }

    fun dismissPendingLaundry() {
        calendarRepository.clearPendingLaundryBanner()
    }

    val data: StateFlow<CalendarDataSnapshot> = combine(
        _selectedMonth,
        _selectedEpochDay,
        closetRepository.observeAllItems(),
        calendarRepository.observeWearLogs(),
        stylistRepository.observeOutfits(),
        profileRepository.observeCooldownRules()
    ) { arr ->
        val month = arr[0] as YearMonth
        val day = arr[1] as Long
        @Suppress("UNCHECKED_CAST")
        val items = arr[2] as List<ClothingItemEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = arr[3] as List<WearLogEntity>
        @Suppress("UNCHECKED_CAST")
        val outfits = arr[4] as List<OutfitEntity>
        @Suppress("UNCHECKED_CAST")
        val rules = arr[5] as List<com.fitvault.app.data.local.db.CooldownRuleEntity>

        val byDay = logs.groupBy { it.dateEpochDay }
        val statuses = filterEngine.computeCooldownStatuses(items, rules)
        val activeCooldowns = statuses
            .filter { it.isClean && !it.isEligible }
            .sortedBy { it.daysRemaining }

        CalendarDataSnapshot(
            selectedMonth = month,
            selectedEpochDay = day,
            allItems = items,
            itemsById = items.associateBy { it.id },
            outfitsById = outfits.associateBy { it.id },
            logsByDay = byDay,
            selectedDayLogs = byDay[day].orEmpty(),
            cooldownItems = activeCooldowns,
            stats = calendarRepository.computeStats(items, logs, rules)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarDataSnapshot())

    fun selectDay(epochDay: Long) {
        _selectedEpochDay.value = epochDay
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun logCustomWear(itemIds: List<String>, occasion: String, outfitId: String? = null, notes: String? = null) {
        val epochDay = _selectedEpochDay.value
        viewModelScope.launch {
            calendarRepository.logWear(
                dateEpochDay = epochDay,
                itemIds = itemIds,
                occasion = occasion,
                outfitId = outfitId,
                notes = notes
            )
            _statusMessage.value = "Wear logged for ${DateUtils.formatEpochDay(epochDay)}."
        }
    }

    fun markItemsLaundry(itemIds: List<String>) {
        viewModelScope.launch {
            closetRepository.setAvailabilityForIds(itemIds, "IN_LAUNDRY")
            _statusMessage.value = "Moved worn items to Laundry."
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            calendarRepository.deleteLog(logId)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    class Factory(
        private val calendarRepository: CalendarRepository,
        private val closetRepository: ClosetRepository,
        private val stylistRepository: StylistRepository,
        private val profileRepository: ProfileRepository,
        private val filterEngine: WardrobeFilterEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CalendarLogViewModel(
                calendarRepository,
                closetRepository,
                stylistRepository,
                profileRepository,
                filterEngine
            ) as T
    }
}
