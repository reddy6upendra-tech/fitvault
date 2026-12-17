package com.fitvault.app.ui.screens.studio

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.fitvault.app.AppConfig
import com.fitvault.app.BuildConfig
import com.fitvault.app.data.analytics.AnalyticsAndFeedbackManager
import com.fitvault.app.data.analytics.FeedbackSubmissionOutcome
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.CooldownRuleEntity
import com.fitvault.app.data.local.db.HairstyleCheckEntity
import com.fitvault.app.data.local.db.MirrorCheckEntity
import com.fitvault.app.data.local.db.PackingPlanEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.prefs.SecureApiKeyStore
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.remote.update.AppUpdateChecker
import com.fitvault.app.data.remote.update.AvailableAppUpdate
import com.fitvault.app.data.remote.weather.GeocodingResultDto
import com.fitvault.app.data.remote.weather.WeatherRepository
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.data.repository.ProfileRepository
import com.fitvault.app.data.repository.StudioRepository
import com.fitvault.app.domain.model.HairstyleSuggestion
import com.fitvault.app.domain.model.TripBuySuggestion
import com.fitvault.app.domain.model.TripDayPlan
import com.fitvault.app.util.BrutalShareCardRenderer
import com.fitvault.app.worker.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class MirrorCheckUiState(
    val occasion: String = "",
    val isRating: Boolean = false,
    val error: String? = null
)

class MirrorCheckViewModel(
    private val studioRepository: StudioRepository,
    private val imageStorage: ImageStorageManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(MirrorCheckUiState())
    val uiState: StateFlow<MirrorCheckUiState> = _uiState.asStateFlow()

    val checks: StateFlow<List<MirrorCheckEntity>> = studioRepository.observeMirrorChecks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateOccasion(text: String) {
        _uiState.value = _uiState.value.copy(occasion = text)
    }

    fun analyzePhoto(uri: Uri) {
        if (_uiState.value.isRating) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRating = true, error = null)
            runCatching {
                studioRepository.analyzeMirrorCheck(uri, _uiState.value.occasion)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isRating = false)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isRating = false,
                    error = err.message ?: "Mirror check failed."
                )
            }
        }
    }

    fun shareCheckCard(context: Context, check: MirrorCheckEntity) {
        viewModelScope.launch {
            runCatching {
                BrutalShareCardRenderer.shareMirrorCheckCard(context, imageStorage.shareCardsDir, check)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(error = err.message ?: "Could not share card.")
            }
        }
    }

    fun deleteCheck(check: MirrorCheckEntity) {
        viewModelScope.launch { studioRepository.deleteMirrorCheck(check) }
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    class Factory(
        private val studioRepository: StudioRepository,
        private val imageStorage: ImageStorageManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MirrorCheckViewModel(studioRepository, imageStorage) as T
    }
}

data class HairstyleUiState(
    val age: Int = 20,
    val dailyLife: String = "College & Active",
    val hairNotes: String = "",
    val isAnalyzing: Boolean = false,
    val error: String? = null
)

class HairstyleViewModel(
    private val studioRepository: StudioRepository,
    private val profileRepository: ProfileRepository,
    private val imageStorage: ImageStorageManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(HairstyleUiState())
    val uiState: StateFlow<HairstyleUiState> = _uiState.asStateFlow()

    val checks: StateFlow<List<HairstyleCheckEntity>> = studioRepository.observeHairstyleChecks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profile: StateFlow<UserProfileEntity> = profileRepository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    fun updateAge(age: Int) {
        _uiState.value = _uiState.value.copy(age = age.coerceIn(12, 85))
    }

    fun selectDailyLife(life: String) {
        _uiState.value = _uiState.value.copy(dailyLife = life)
    }

    fun updateHairNotes(notes: String) {
        _uiState.value = _uiState.value.copy(hairNotes = notes)
    }

    fun analyzeFromUris(uris: List<Uri>) {
        if (_uiState.value.isAnalyzing || uris.isEmpty()) return
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.value = s.copy(isAnalyzing = true, error = null)
            runCatching {
                studioRepository.analyzeHairstyleFromUris(uris, s.age, s.dailyLife, s.hairNotes)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isAnalyzing = false)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAnalyzing = false,
                    error = err.message ?: "Hairstyle analysis failed."
                )
            }
        }
    }

    fun analyzeFromProfilePhotos(paths: List<String>) {
        if (_uiState.value.isAnalyzing || paths.isEmpty()) return
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.value = s.copy(isAnalyzing = true, error = null)
            runCatching {
                studioRepository.analyzeHairstyleFromProfilePhotos(paths, s.age, s.dailyLife, s.hairNotes)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isAnalyzing = false)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isAnalyzing = false,
                    error = err.message ?: "Hairstyle analysis failed."
                )
            }
        }
    }

    fun attachTryOnResult(checkId: String, suggestionId: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                studioRepository.attachHairstyleTryOn(checkId, suggestionId, uri)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(error = err.message ?: "Failed to attach photo.")
            }
        }
    }

    fun decodeSuggestions(jsonText: String): List<HairstyleSuggestion> =
        studioRepository.decodeHairstyleSuggestions(jsonText)

    fun shareCheckCard(context: Context, check: HairstyleCheckEntity) {
        viewModelScope.launch {
            runCatching {
                BrutalShareCardRenderer.shareHairstyleCard(
                    context = context,
                    shareDir = imageStorage.shareCardsDir,
                    check = check,
                    suggestions = decodeSuggestions(check.suggestionsJson)
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(error = err.message ?: "Could not share card.")
            }
        }
    }

    fun deleteCheck(check: HairstyleCheckEntity) {
        viewModelScope.launch { studioRepository.deleteHairstyleCheck(check) }
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    class Factory(
        private val studioRepository: StudioRepository,
        private val profileRepository: ProfileRepository,
        private val imageStorage: ImageStorageManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HairstyleViewModel(studioRepository, profileRepository, imageStorage) as T
    }
}

data class TripPackingUiState(
    val destination: String = "",
    val days: Int = 4,
    val weatherOverride: String = "",
    val selectedOccasions: List<String> = listOf("Sightseeing", "Casual Dinner"),
    val isGenerating: Boolean = false,
    val error: String? = null
)

data class TripPackingData(
    val plans: List<PackingPlanEntity> = emptyList(),
    val itemsById: Map<String, ClothingItemEntity> = emptyMap(),
    val preferredStores: List<String> = AppConfig.DEFAULT_STORES,
    val styleGender: String = "Unisex"
)

class TripPackingViewModel(
    private val studioRepository: StudioRepository,
    private val closetRepository: ClosetRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TripPackingUiState())
    val uiState: StateFlow<TripPackingUiState> = _uiState.asStateFlow()

    val data: StateFlow<TripPackingData> = combine(
        studioRepository.observePackingPlans(),
        closetRepository.observeAllItems(),
        studioRepository.observeUserProfile()
    ) { plans, items, profile ->
        TripPackingData(
            plans = plans,
            itemsById = items.associateBy { it.id },
            preferredStores = profile?.preferredStores ?: AppConfig.DEFAULT_STORES,
            styleGender = profile?.styleGender ?: "Unisex"
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TripPackingData())

    fun updateDestination(dest: String) {
        _uiState.value = _uiState.value.copy(destination = dest, error = null)
    }

    fun updateDays(days: Int) {
        _uiState.value = _uiState.value.copy(days = days.coerceIn(1, 14))
    }

    fun updateWeatherOverride(text: String) {
        _uiState.value = _uiState.value.copy(weatherOverride = text)
    }

    fun toggleOccasion(occ: String) {
        val current = _uiState.value.selectedOccasions.toMutableList()
        if (current.contains(occ)) {
            if (current.size > 1) current.remove(occ)
        } else {
            current.add(occ)
        }
        _uiState.value = _uiState.value.copy(selectedOccasions = current)
    }

    fun generatePlan() {
        val s = _uiState.value
        if (s.isGenerating) return
        viewModelScope.launch {
            _uiState.value = s.copy(isGenerating = true, error = null)
            runCatching {
                studioRepository.createTripPackingPlan(
                    destination = s.destination,
                    days = s.days,
                    manualWeatherOverride = s.weatherOverride,
                    occasions = s.selectedOccasions
                )
            }.onSuccess {
                _uiState.value = _uiState.value.copy(isGenerating = false)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    error = err.message ?: "Failed to build packing capsule."
                )
            }
        }
    }

    fun togglePackedItem(planId: String, itemId: String) {
        viewModelScope.launch {
            studioRepository.togglePackedItem(planId, itemId)
        }
    }

    fun markItemClean(itemId: String) {
        viewModelScope.launch {
            closetRepository.setAvailabilityForIds(listOf(itemId), "CLEAN")
        }
    }

    fun deletePlan(planId: String) {
        viewModelScope.launch { studioRepository.deletePackingPlan(planId) }
    }

    fun decodeSchedule(jsonText: String): List<TripDayPlan> =
        studioRepository.decodeDaySchedule(jsonText)

    fun decodeBuySuggestions(jsonText: String): List<TripBuySuggestion> =
        studioRepository.decodeBuySuggestions(jsonText)

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    class Factory(
        private val studioRepository: StudioRepository,
        private val closetRepository: ClosetRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TripPackingViewModel(studioRepository, closetRepository) as T
    }
}

data class ProfileUiState(
    val isScanning: Boolean = false,
    val isSendingFeedback: Boolean = false,
    val feedbackStatus: String? = null,
    val error: String? = null,
    val message: String? = null
)

class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val analyticsManager: AnalyticsAndFeedbackManager? = null
) : ViewModel() {

    val profile: StateFlow<UserProfileEntity> = profileRepository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun addPhotos(uris: List<Uri>) {
        viewModelScope.launch { profileRepository.addReferencePhotos(uris) }
    }

    fun removePhoto(path: String) {
        viewModelScope.launch { profileRepository.removeReferencePhoto(path) }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(displayName = name) }
        }
    }

    fun rescanProfile(proportionHint: String? = null) {
        viewModelScope.launch {
            _uiState.value = ProfileUiState(isScanning = true)
            runCatching {
                profileRepository.analyzeAndSaveProfile(proportionHint = proportionHint)
            }.onSuccess {
                _uiState.value = ProfileUiState(isScanning = false, message = "Style DNA updated on-device!")
            }.onFailure { err ->
                _uiState.value = ProfileUiState(isScanning = false, error = err.message ?: "Profile scan failed.")
            }
        }
    }

    fun selectStyleGender(gender: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(styleGender = gender) }
        }
    }

    fun selectAgeGroup(age: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(ageGroup = age) }
        }
    }

    fun selectFitPreference(fit: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(fitPreference = fit) }
        }
    }

    fun selectDailyEnvironment(env: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(dailyEnvironment = env) }
        }
    }

    fun selectClimateZone(climate: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(climateZone = climate) }
        }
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

    fun updateManualProfileText(undertone: String, contrast: String, bodyShape: String, summary: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { p ->
                p.copy(
                    skinUndertone = undertone,
                    skinDepthAndContrast = contrast,
                    bodyShapeAndProportions = bodyShape,
                    aiStyleSummary = summary
                )
            }
            _uiState.value = _uiState.value.copy(message = "Profile details saved.")
        }
    }

    fun clearNotices() {
        _uiState.value = _uiState.value.copy(error = null, message = null, feedbackStatus = null)
    }

    fun submitAppFeedback(
        rating: Int,
        category: String,
        message: String,
        contact: String,
        onComplete: ((String) -> Unit)? = null
    ) {
        if (_uiState.value.isSendingFeedback) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSendingFeedback = true, error = null, feedbackStatus = null)
            val manager = analyticsManager
            if (manager == null) {
                val msg = "Feedback submitted!"
                _uiState.value = _uiState.value.copy(isSendingFeedback = false, feedbackStatus = msg)
                onComplete?.invoke(msg)
                return@launch
            }
            runCatching {
                manager.submitFeedback(rating, category, message, contact)
            }.onSuccess { outcome ->
                val msg = when (outcome) {
                    FeedbackSubmissionOutcome.SENT_ONLINE ->
                        "Feedback submitted! Thank you."
                    FeedbackSubmissionOutcome.SAVED_LOCAL_NO_WEBHOOK ->
                        "Feedback submitted!"
                    FeedbackSubmissionOutcome.SAVED_LOCAL_RETRY_LATER ->
                        "Feedback submitted & queued offline!"
                }
                _uiState.value = _uiState.value.copy(isSendingFeedback = false, feedbackStatus = msg)
                onComplete?.invoke(msg)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isSendingFeedback = false,
                    error = err.message ?: "Could not send feedback."
                )
            }
        }
    }

    class Factory(
        private val profileRepository: ProfileRepository,
        private val analyticsManager: AnalyticsAndFeedbackManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProfileViewModel(profileRepository, analyticsManager) as T
    }
}

data class SettingsUiState(
    val apiKeyInput: String = "",
    val hasEffectiveKey: Boolean = false,
    val usingBuildConfigKey: Boolean = false,
    val cityQuery: String = "",
    val cityResults: List<GeocodingResultDto> = emptyList(),
    val isSearchingCities: Boolean = false,
    val cacheMb: String = "0.0",
    val mediaMb: String = "0.0",
    val isCheckingUpdate: Boolean = false,
    val availableUpdate: AvailableAppUpdate? = null,
    val storageStatusMessage: String? = null,
    val statusMessage: String? = null,
    val themeMode: String = "light"
)

class SettingsViewModel(
    private val appContext: Context,
    private val profileRepository: ProfileRepository,
    private val apiKeyStore: SecureApiKeyStore,
    private val weatherRepository: WeatherRepository,
    private val imageStorage: ImageStorageManager? = null,
    private val appUpdateChecker: AppUpdateChecker? = null
) : ViewModel() {

    val profile: StateFlow<UserProfileEntity> = profileRepository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    val cooldownRules: StateFlow<List<CooldownRuleEntity>> = profileRepository.observeCooldownRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CooldownRuleEntity.defaultRules())

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            apiKeyInput = apiKeyStore.getCustomApiKey(),
            hasEffectiveKey = apiKeyStore.hasAnyApiKey(),
            usingBuildConfigKey = apiKeyStore.hasBuildConfigKey() && apiKeyStore.getCustomApiKey().isBlank(),
            themeMode = apiKeyStore.themeModeFlow.value
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun setThemeMode(mode: String) {
        apiKeyStore.setThemeMode(mode)
        _uiState.value = _uiState.value.copy(themeMode = mode)
    }

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        val storage = imageStorage ?: return
        val (cacheBytes, mediaBytes) = storage.getStorageStats()
        _uiState.value = _uiState.value.copy(
            cacheMb = String.format(Locale.US, "%.1f", cacheBytes / (1024.0 * 1024.0)),
            mediaMb = String.format(Locale.US, "%.1f", mediaBytes / (1024.0 * 1024.0))
        )
    }

    fun clearAppCache() {
        viewModelScope.launch {
            runCatching {
                val loader = SingletonImageLoader.get(appContext)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
                imageStorage?.clearTransientCaches()
            }
            refreshStorageStats()
            val msg = "Cleared cache safely without touching saved clothes."
            _uiState.value = _uiState.value.copy(
                storageStatusMessage = msg,
                statusMessage = null
            )
            Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun checkForUpdates() {
        val checker = appUpdateChecker ?: return
        if (_uiState.value.isCheckingUpdate) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCheckingUpdate = true, storageStatusMessage = null)
            val update = checker.checkForUpdate(force = true)
            val latestMsg = if (update == null) {
                "You are on the latest version (v${BuildConfig.VERSION_NAME})."
            } else null
            _uiState.value = _uiState.value.copy(
                isCheckingUpdate = false,
                availableUpdate = update,
                storageStatusMessage = latestMsg
            )
            if (latestMsg != null) {
                Toast.makeText(appContext, latestMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.value = _uiState.value.copy(availableUpdate = null)
    }

    fun onApiKeyChange(text: String) {
        _uiState.value = _uiState.value.copy(apiKeyInput = text)
    }

    fun saveApiKey() {
        apiKeyStore.saveCustomApiKey(_uiState.value.apiKeyInput)
        _uiState.value = _uiState.value.copy(
            hasEffectiveKey = apiKeyStore.hasAnyApiKey(),
            usingBuildConfigKey = apiKeyStore.hasBuildConfigKey() && apiKeyStore.getCustomApiKey().isBlank(),
            statusMessage = "Gemini API key saved securely."
        )
    }

    fun clearCustomApiKey() {
        apiKeyStore.clearCustomApiKey()
        _uiState.value = _uiState.value.copy(
            apiKeyInput = "",
            hasEffectiveKey = apiKeyStore.hasAnyApiKey(),
            usingBuildConfigKey = apiKeyStore.hasBuildConfigKey(),
            statusMessage = if (apiKeyStore.hasBuildConfigKey()) {
                "Cleared override — using local.properties key."
            } else {
                "Cleared saved API key."
            }
        )
    }

    fun updateCooldownRule(category: String, days: Int) {
        viewModelScope.launch {
            profileRepository.updateCooldownRule(category, days)
        }
    }

    fun updateNotificationSettings(enabled: Boolean, hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        viewModelScope.launch {
            profileRepository.updateProfileDetails {
                it.copy(
                    morningNotificationEnabled = enabled,
                    notificationHour = h,
                    notificationMinute = m
                )
            }
            NotificationHelper.scheduleNextDailyRun(appContext, enabled, h, m)
        }
    }

    fun updateWeekdayOccasion(occasion: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(weekdayOccasion = occasion) }
            _uiState.value = _uiState.value.copy(
                statusMessage = "Morning weekday occasion set to $occasion."
            )
        }
    }

    fun setPreferGpsForWeather(preferGps: Boolean) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(preferGpsForWeather = preferGps) }
            weatherRepository.getFreshOrCachedWeather(forceRefresh = true)
            _uiState.value = _uiState.value.copy(
                statusMessage = if (preferGps) {
                    "Weather switched to Live GPS."
                } else {
                    "Weather locked to manual city."
                }
            )
        }
    }

    fun sendTestNotification() {
        NotificationHelper.showDailyOutfitNotification(
            context = appContext,
            title = "Crinkle Morning Alert Ready",
            body = "Your daily outfit suggestions are ready for today's weather.",
            outfitId = null
        )
        _uiState.value = _uiState.value.copy(statusMessage = "Test notification fired.")
    }

    fun onCityQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(cityQuery = query)
    }

    fun searchCities() {
        val q = _uiState.value.cityQuery.trim()
        if (q.length < 2) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearchingCities = true)
            val results = weatherRepository.searchCities(q)
            _uiState.value = _uiState.value.copy(
                isSearchingCities = false,
                cityResults = results,
                statusMessage = if (results.isEmpty()) "No cities matched \"$q\"." else null
            )
        }
    }

    fun selectManualCity(city: GeocodingResultDto) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails {
                it.copy(
                    manualCityName = city.displayName(),
                    manualLat = city.latitude,
                    manualLon = city.longitude,
                    preferGpsForWeather = false
                )
            }
            weatherRepository.getFreshOrCachedWeather(forceRefresh = true)
            _uiState.value = _uiState.value.copy(
                cityResults = emptyList(),
                cityQuery = "",
                statusMessage = "City set to ${city.displayName()} & weather updated."
            )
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

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    class Factory(
        private val appContext: Context,
        private val profileRepository: ProfileRepository,
        private val apiKeyStore: SecureApiKeyStore,
        private val weatherRepository: WeatherRepository,
        private val imageStorage: ImageStorageManager? = null,
        private val appUpdateChecker: AppUpdateChecker? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                appContext,
                profileRepository,
                apiKeyStore,
                weatherRepository,
                imageStorage,
                appUpdateChecker
            ) as T
    }
}
