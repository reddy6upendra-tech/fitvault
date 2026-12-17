package com.fitvault.app.ui.screens.fit

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fitvault.app.AppConfig
import com.fitvault.app.data.analytics.AnalyticsAndFeedbackManager
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.db.WeatherCacheEntity
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.remote.weather.WeatherRepository
import com.fitvault.app.data.repository.CalendarRepository
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.data.repository.ProfileRepository
import com.fitvault.app.data.repository.StylistRepository
import com.fitvault.app.domain.engine.WardrobeFilterEngine
import com.fitvault.app.domain.model.PendingLaundryBanner
import com.fitvault.app.util.BrutalShareCardRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FitUiState(
    val selectedOccasion: String = AppConfig.OCCASIONS.first(),
    val customPrompt: String = "",
    val includeCooldownItems: Boolean = false,
    val isGeneratingOutfits: Boolean = false,
    val isRefreshingWeather: Boolean = false,
    val tryingOnOutfitIds: Set<String> = emptySet(),
    val error: String? = null,
    val fullscreenTryOnPath: String? = null,
    val shareNudgeDismissedSession: Boolean = false,
    val feedbackNudgeDismissedSession: Boolean = false
)

data class FitDataSnapshot(
    val profile: UserProfileEntity = UserProfileEntity(),
    val allItems: List<ClothingItemEntity> = emptyList(),
    val itemsById: Map<String, ClothingItemEntity> = emptyMap(),
    val outfits: List<OutfitEntity> = emptyList(),
    val weather: WeatherCacheEntity? = null,
    val cleanCount: Int = 0,
    val eligibleCount: Int = 0,
    val onCooldownCount: Int = 0
)

class FitViewModel(
    private val stylistRepository: StylistRepository,
    private val closetRepository: ClosetRepository,
    private val profileRepository: ProfileRepository,
    private val calendarRepository: CalendarRepository,
    private val weatherRepository: WeatherRepository,
    private val filterEngine: WardrobeFilterEngine,
    private val imageStorage: ImageStorageManager,
    private val analyticsManager: AnalyticsAndFeedbackManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(FitUiState())
    val uiState: StateFlow<FitUiState> = _uiState.asStateFlow()

    val dataSnapshot: StateFlow<FitDataSnapshot> = combine(
        profileRepository.observeProfile(),
        closetRepository.observeAllItems(),
        stylistRepository.observeOutfits(),
        weatherRepository.observeCachedWeather(),
        profileRepository.observeCooldownRules()
    ) { profile, items, outfits, weather, rules ->
        val statuses = filterEngine.computeCooldownStatuses(items, rules)
        val cleanCount = statuses.count { it.isClean }
        val eligibleCount = statuses.count { it.isEligible }
        val onCooldown = statuses.count { it.isClean && !it.isEligible }
        FitDataSnapshot(
            profile = profile,
            allItems = items,
            itemsById = items.associateBy { it.id },
            outfits = outfits,
            weather = weather,
            cleanCount = cleanCount,
            eligibleCount = eligibleCount,
            onCooldownCount = onCooldown
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FitDataSnapshot())

    init {
        refreshWeather(forceRefresh = false)
    }

    fun selectOccasion(occasion: String) {
        _uiState.value = _uiState.value.copy(selectedOccasion = occasion, error = null)
    }

    fun updateCustomPrompt(prompt: String) {
        _uiState.value = _uiState.value.copy(customPrompt = prompt)
    }

    fun toggleIncludeCooldown(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeCooldownItems = include)
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun refreshWeather(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshingWeather = true)
            weatherRepository.getFreshOrCachedWeather(forceRefresh = forceRefresh)
            _uiState.value = _uiState.value.copy(isRefreshingWeather = false)
        }
    }

    fun generateOutfits() {
        val current = _uiState.value
        if (current.isGeneratingOutfits) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isGeneratingOutfits = true, error = null)
            runCatching {
                stylistRepository.generateOutfits(
                    occasion = current.selectedOccasion,
                    customPrompt = current.customPrompt,
                    includeCooldownItems = current.includeCooldownItems,
                    outfitCount = 3
                )
            }.onSuccess {
                analyticsManager?.trackEvent("fit_generated", mapOf("occasion" to current.selectedOccasion))
                _uiState.value = _uiState.value.copy(isGeneratingOutfits = false)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isGeneratingOutfits = false,
                    error = err.message ?: "Failed to generate outfits."
                )
            }
        }
    }

    fun generateVirtualTryOn(outfitId: String) {
        if (_uiState.value.tryingOnOutfitIds.contains(outfitId)) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                tryingOnOutfitIds = _uiState.value.tryingOnOutfitIds + outfitId,
                error = null
            )
            runCatching {
                stylistRepository.generateVirtualTryOn(outfitId)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(
                    tryingOnOutfitIds = _uiState.value.tryingOnOutfitIds - outfitId
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    tryingOnOutfitIds = _uiState.value.tryingOnOutfitIds - outfitId,
                    error = err.message ?: "Virtual Try-On failed."
                )
            }
        }
    }

    fun attachImportedTryOn(outfitId: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                stylistRepository.attachTryOnImageFromUri(outfitId, uri)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(error = err.message ?: "Failed to save try-on image.")
            }
        }
    }

    fun swapOutfitPiece(outfitId: String, oldItemId: String, newItemId: String) {
        viewModelScope.launch {
            stylistRepository.swapOutfitItem(outfitId, oldItemId, newItemId)
        }
    }

    fun togglePinOutfit(outfit: OutfitEntity) {
        viewModelScope.launch {
            stylistRepository.togglePinned(outfit.id, outfit.isPinned)
        }
    }

    fun shareOutfitCard(context: Context, outfit: OutfitEntity, items: List<ClothingItemEntity>) {
        analyticsManager?.markOutfitShared()
        _uiState.value = _uiState.value.copy(shareNudgeDismissedSession = true)
        viewModelScope.launch {
            runCatching {
                BrutalShareCardRenderer.shareOutfitCard(
                    context = context,
                    shareDir = imageStorage.shareCardsDir,
                    outfit = outfit,
                    items = items
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(error = err.message ?: "Could not share outfit card.")
            }
        }
    }

    fun shouldShowShareNudge(hasOutfits: Boolean): Boolean {
        if (_uiState.value.shareNudgeDismissedSession) return false
        return analyticsManager?.shouldShowShareNudge(hasOutfits) == true
    }

    fun dismissShareNudge() {
        analyticsManager?.dismissShareNudge()
        _uiState.value = _uiState.value.copy(shareNudgeDismissedSession = true)
    }

    fun shouldShowFeedbackNudge(closetCount: Int): Boolean {
        if (_uiState.value.feedbackNudgeDismissedSession) return false
        return analyticsManager?.shouldShowFeedbackNudge(closetCount) == true
    }

    fun dismissFeedbackNudge() {
        analyticsManager?.dismissFeedbackNudge()
        _uiState.value = _uiState.value.copy(feedbackNudgeDismissedSession = true)
    }

    fun submitQuickAppRating(rating: Int, message: String, onDone: () -> Unit) {
        viewModelScope.launch {
            analyticsManager?.submitFeedback(
                rating = rating,
                category = "General",
                message = message,
                contact = ""
            )
            _uiState.value = _uiState.value.copy(feedbackNudgeDismissedSession = true)
            onDone()
        }
    }

    fun shareCustomOutfitCard(context: Context, items: List<ClothingItemEntity>, occasion: String) {
        if (items.isEmpty()) return
        val synthetic = OutfitEntity(
            id = "mix_${System.currentTimeMillis()}",
            title = items.take(2).joinToString(" & ") { it.primaryColor }.ifBlank { "Crinkle Mix" },
            occasion = occasion,
            itemIds = items.map { it.id },
            stylingNotes = "Mixed & matched on Crinkle",
            bodyAndSkinMatchReason = items.joinToString(" · ") { it.name },
            createdAt = System.currentTimeMillis()
        )
        shareOutfitCard(context, synthetic, items)
    }

    fun wearCustomOutfitToday(items: List<ClothingItemEntity>, occasion: String, onNavigateToLog: () -> Unit) {
        if (items.isEmpty()) return
        val synthetic = OutfitEntity(
            id = "mix_${System.currentTimeMillis()}",
            title = items.take(2).joinToString(" & ") { it.primaryColor }.ifBlank { "Crinkle Mix" },
            occasion = occasion,
            itemIds = items.map { it.id },
            stylingNotes = "Mixed & matched on Crinkle",
            bodyAndSkinMatchReason = items.joinToString(" · ") { it.name },
            createdAt = System.currentTimeMillis()
        )
        wearToday(synthetic, onNavigateToLog)
    }

    fun wearToday(outfit: OutfitEntity, onNavigateToLog: () -> Unit) {
        viewModelScope.launch {
            val itemsMap = dataSnapshot.value.itemsById
            stylistRepository.wearOutfitToday(outfit, dataSnapshot.value.weather)
            val topIds = outfit.itemIds.filter { id ->
                itemsMap[id]?.category in listOf("TOP", "ETHNIC", "FULL_BODY")
            }
            val candidateIds = topIds.ifEmpty { outfit.itemIds.take(1) }
            val topName = itemsMap[candidateIds.firstOrNull()]?.name ?: "worn top"
            calendarRepository.setPendingLaundryBanner(
                PendingLaundryBanner(
                    itemIds = candidateIds,
                    message = "Logged \"${outfit.title}\" for today! Move $topName to Laundry?"
                )
            )
            analyticsManager?.trackEvent("outfit_worn", mapOf("occasion" to outfit.occasion))
            onNavigateToLog()
        }
    }

    fun submitFeedback(outfitId: String, score: Int, note: String? = null) {
        viewModelScope.launch {
            stylistRepository.submitFeedback(outfitId, score, note)
        }
    }

    fun openFullscreenTryOn(path: String) {
        _uiState.value = _uiState.value.copy(fullscreenTryOnPath = path)
    }

    fun closeFullscreenTryOn() {
        _uiState.value = _uiState.value.copy(fullscreenTryOnPath = null)
    }

    class Factory(
        private val stylistRepository: StylistRepository,
        private val closetRepository: ClosetRepository,
        private val profileRepository: ProfileRepository,
        private val calendarRepository: CalendarRepository,
        private val weatherRepository: WeatherRepository,
        private val filterEngine: WardrobeFilterEngine,
        private val imageStorage: ImageStorageManager,
        private val analyticsManager: AnalyticsAndFeedbackManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FitViewModel(
                stylistRepository,
                closetRepository,
                profileRepository,
                calendarRepository,
                weatherRepository,
                filterEngine,
                imageStorage,
                analyticsManager
            ) as T
    }
}
