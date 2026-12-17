package com.fitvault.app.ui.screens.shop

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.ShoppingRecommendationEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.data.repository.ProfileRepository
import com.fitvault.app.data.repository.ShoppingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShopDataSnapshot(
    val profile: UserProfileEntity = UserProfileEntity(),
    val recommendations: List<ShoppingRecommendationEntity> = emptyList(),
    val itemsById: Map<String, ClothingItemEntity> = emptyMap(),
    val closetSize: Int = 0
)

data class ShopUiState(
    val selectedOccasion: String = "Everyday / Versatile",
    val focusMode: String = "ALL", // ALL, ACCESSORIES, CLOTHES
    val isAnalyzing: Boolean = false,
    val isImportingPurchased: Boolean = false,
    val statusBanner: String? = null,
    val error: String? = null
)

class ShopViewModel(
    private val shoppingRepository: ShoppingRepository,
    private val profileRepository: ProfileRepository,
    private val closetRepository: ClosetRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ShopUiState())
    val uiState: StateFlow<ShopUiState> = _uiState.asStateFlow()

    val data: StateFlow<ShopDataSnapshot> = combine(
        profileRepository.observeProfile(),
        shoppingRepository.observeRecommendations(),
        closetRepository.observeAllItems()
    ) { profile, recs, items ->
        ShopDataSnapshot(
            profile = profile,
            recommendations = recs,
            itemsById = items.associateBy { it.id },
            closetSize = items.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShopDataSnapshot())

    fun selectOccasion(occasion: String) {
        _uiState.value = _uiState.value.copy(selectedOccasion = occasion)
    }

    fun selectFocusMode(mode: String) {
        _uiState.value = _uiState.value.copy(focusMode = mode)
    }

    fun toggleAesthetic(aesthetic: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { p ->
                val list = p.targetAesthetics.toMutableList()
                if (list.contains(aesthetic)) {
                    if (list.size > 1) list.remove(aesthetic)
                } else {
                    list.add(aesthetic)
                }
                p.copy(targetAesthetics = list)
            }
        }
    }

    fun toggleStore(store: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { p ->
                val list = p.preferredStores.toMutableList()
                if (list.contains(store)) {
                    if (list.size > 1) list.remove(store)
                } else {
                    list.add(store)
                }
                p.copy(preferredStores = list)
            }
        }
    }

    fun updateBudget(min: Int, max: Int) {
        val cleanMin = min.coerceAtLeast(0)
        val cleanMax = max.coerceAtLeast(0)
        viewModelScope.launch {
            profileRepository.updateProfileDetails { p ->
                p.copy(budgetMin = cleanMin, budgetMax = cleanMax)
            }
        }
    }

    fun analyzeGaps() {
        if (_uiState.value.isAnalyzing) return
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.value = current.copy(isAnalyzing = true, error = null)
            runCatching {
                shoppingRepository.analyzeWardrobeGaps(
                    occasion = current.selectedOccasion,
                    focusMode = current.focusMode
                )
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isAnalyzing = false)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAnalyzing = false,
                    error = err.message ?: "Gap analysis failed."
                )
            }
        }
    }

    fun togglePurchased(id: String, current: Boolean) {
        viewModelScope.launch {
            shoppingRepository.setPurchased(id, !current)
        }
    }

    fun addPurchasedToCloset(uri: Uri) {
        if (_uiState.value.isImportingPurchased) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isImportingPurchased = true,
                error = null,
                statusBanner = null
            )
            runCatching {
                closetRepository.intakePhotos(listOf(uri))
            }.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isImportingPurchased = false,
                    statusBanner = "Added item to your Closet!"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isImportingPurchased = false,
                    error = err.message ?: "Failed to add photo to Closet."
                )
            }
        }
    }

    fun dismissStatusBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    class Factory(
        private val shoppingRepository: ShoppingRepository,
        private val profileRepository: ProfileRepository,
        private val closetRepository: ClosetRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ShopViewModel(shoppingRepository, profileRepository, closetRepository) as T
    }
}
