package com.fitvault.app.ui.screens.closet

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fitvault.app.data.analytics.AnalyticsAndFeedbackManager
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.data.repository.ProfileRepository
import com.fitvault.app.domain.engine.ColorBalanceCalculator
import com.fitvault.app.domain.engine.ColorBalanceSummary
import com.fitvault.app.domain.model.WardrobeIntakeProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClosetFilterState(
    val searchQuery: String = "",
    val selectedCategory: String = "ALL",
    val selectedStatus: String = "ALL",
    val selectedFormality: String = "ALL",
    val importCategoryHint: String = "AUTO",
    val error: String? = null
)

class ClosetViewModel(
    private val closetRepository: ClosetRepository,
    profileRepository: ProfileRepository,
    private val analyticsManager: AnalyticsAndFeedbackManager? = null
) : ViewModel() {

    private val _filterState = MutableStateFlow(ClosetFilterState())
    val filterState: StateFlow<ClosetFilterState> = _filterState.asStateFlow()

    private val _reanalyzingItemId = MutableStateFlow<String?>(null)
    val reanalyzingItemId: StateFlow<String?> = _reanalyzingItemId.asStateFlow()

    private val _detailMessage = MutableStateFlow<String?>(null)
    val detailMessage: StateFlow<String?> = _detailMessage.asStateFlow()

    val intakeProgress: StateFlow<WardrobeIntakeProgress> = closetRepository.intakeProgress
    val allItems: StateFlow<List<ClothingItemEntity>> = closetRepository.observeAllItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentImportedItems: StateFlow<List<ClothingItemEntity>> = combine(
        allItems,
        intakeProgress
    ) { items, prog ->
        if (prog.isRunning || prog.recentItemIds.isEmpty()) emptyList()
        else {
            val idSet = prog.recentItemIds.toSet()
            items.filter { it.id in idSet }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val colorBalance: StateFlow<ColorBalanceSummary> = combine(
        allItems,
        profileRepository.observeProfile()
    ) { items, profile ->
        ColorBalanceCalculator.analyze(items, profile)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ColorBalanceSummary())

    val filteredItems: StateFlow<List<ClothingItemEntity>> = combine(
        allItems,
        _filterState
    ) { items, filter ->
        val q = filter.searchQuery.trim().lowercase()
        items.filter { item ->
            val catOk = filter.selectedCategory == "ALL" || item.category == filter.selectedCategory
            val statusOk = filter.selectedStatus == "ALL" || item.availabilityStatus == filter.selectedStatus
            val formalityOk = filter.selectedFormality == "ALL" || item.formality == filter.selectedFormality
            val queryOk = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.subCategory.lowercase().contains(q) ||
                item.primaryColor.lowercase().contains(q) ||
                item.styleTags.any { it.lowercase().contains(q) }
            catOk && statusOk && formalityOk && queryOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearch(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun selectCategory(category: String) {
        _filterState.value = _filterState.value.copy(selectedCategory = category)
    }

    fun selectStatus(status: String) {
        _filterState.value = _filterState.value.copy(selectedStatus = status)
    }

    fun selectFormality(formality: String) {
        _filterState.value = _filterState.value.copy(selectedFormality = formality)
    }

    fun selectImportCategoryHint(categoryHint: String) {
        _filterState.value = _filterState.value.copy(importCategoryHint = categoryHint)
    }

    fun dismissError() {
        _filterState.value = _filterState.value.copy(error = null)
    }

    fun importPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val hint = _filterState.value.importCategoryHint
        viewModelScope.launch {
            _filterState.value = _filterState.value.copy(error = null)
            runCatching {
                closetRepository.intakePhotos(uris, hint)
                analyticsManager?.trackEvent("closet_import", mapOf("count" to uris.size.toString()))
            }.onFailure { err ->
                _filterState.value = _filterState.value.copy(
                    error = err.message ?: "Failed to import clothes."
                )
            }
        }
    }

    fun toggleLaundry(item: ClothingItemEntity) {
        viewModelScope.launch {
            closetRepository.toggleLaundryStatus(item)
        }
    }

    fun washAllLaundry() {
        viewModelScope.launch {
            closetRepository.washAllLaundry()
        }
    }

    fun observeItem(id: String) = closetRepository.observeItem(id)

    fun saveEditedItem(item: ClothingItemEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            closetRepository.updateItem(item)
            onDone()
        }
    }

    fun deleteItem(item: ClothingItemEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            closetRepository.deleteItem(item)
            onDone()
        }
    }

    fun clearDetailMessage() {
        _detailMessage.value = null
    }

    fun reanalyzeItem(item: ClothingItemEntity) {
        if (_reanalyzingItemId.value != null) return
        viewModelScope.launch {
            _reanalyzingItemId.value = item.id
            _detailMessage.value = null
            runCatching {
                closetRepository.reanalyzeItemWithAi(item)
            }.onSuccess {
                _detailMessage.value = "Tags refreshed on-device!"
            }.onFailure { err ->
                _detailMessage.value = err.message ?: "Failed to re-detect garment tags."
            }
            _reanalyzingItemId.value = null
        }
    }

    fun useOriginalAsCutout(item: ClothingItemEntity) {
        viewModelScope.launch {
            runCatching {
                closetRepository.useOriginalAsCutout(item)
            }.onSuccess {
                _detailMessage.value = "Using original photo as card cutout."
            }.onFailure { err ->
                _detailMessage.value = err.message ?: "Could not switch to original photo."
            }
        }
    }

    fun rotateItem90(item: ClothingItemEntity) {
        if (_reanalyzingItemId.value != null) return
        viewModelScope.launch {
            _reanalyzingItemId.value = item.id
            runCatching {
                closetRepository.rotateItem90(item)
            }.onSuccess {
                _detailMessage.value = "Rotated upright."
            }.onFailure { err ->
                _detailMessage.value = err.message ?: "Could not rotate garment image."
            }
            _reanalyzingItemId.value = null
        }
    }

    fun markItemsAvailability(ids: Collection<String>, status: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            closetRepository.setAvailabilityForIds(ids.toList(), status)
        }
    }

    fun deleteItemsBatch(items: List<ClothingItemEntity>, onDone: () -> Unit = {}) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            closetRepository.deleteItems(items)
            onDone()
        }
    }

    fun quickSetCategory(item: ClothingItemEntity, category: String) {
        viewModelScope.launch {
            closetRepository.quickSetCategory(item, category)
        }
    }

    fun dismissRecentImports() {
        closetRepository.clearRecentIntakeIds()
    }

    class Factory(
        private val closetRepository: ClosetRepository,
        private val profileRepository: ProfileRepository,
        private val analyticsManager: AnalyticsAndFeedbackManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ClosetViewModel(closetRepository, profileRepository, analyticsManager) as T
    }
}
