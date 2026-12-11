package com.fitvault.app.ui.screens.onboarding

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fitvault.app.data.analytics.AnalyticsAndFeedbackManager
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val step: Int = 0,
    val proportionHint: String = "Balanced Proportions",
    val isScanning: Boolean = false,
    val error: String? = null,
    val statusBanner: String? = null
)

class OnboardingViewModel(
    private val profileRepository: ProfileRepository,
    private val analyticsManager: AnalyticsAndFeedbackManager? = null
) : ViewModel() {

    val profile: StateFlow<UserProfileEntity> = profileRepository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun setStep(step: Int) {
        _uiState.value = _uiState.value.copy(step = step.coerceIn(0, 2), error = null)
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(displayName = name) }
        }
    }

    fun selectStyleGender(gender: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(styleGender = gender) }
        }
    }

    fun selectAgeGroup(ageGroup: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { it.copy(ageGroup = ageGroup) }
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

    fun selectProportionHint(hint: String) {
        _uiState.value = _uiState.value.copy(proportionHint = hint)
    }

    fun toggleAesthetic(aesthetic: String) {
        viewModelScope.launch {
            profileRepository.updateProfileDetails { current ->
                val list = current.targetAesthetics.toMutableList()
                if (list.contains(aesthetic)) {
                    if (list.size > 1) list.remove(aesthetic)
                } else {
                    list.add(aesthetic)
                }
                current.copy(targetAesthetics = list)
            }
        }
    }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            profileRepository.addReferencePhotos(uris)
            _uiState.value = _uiState.value.copy(error = null)
        }
    }

    fun removePhoto(path: String) {
        viewModelScope.launch {
            profileRepository.removeReferencePhoto(path)
        }
    }

    fun scanProfile() {
        if (_uiState.value.isScanning) return
        val propHint = _uiState.value.proportionHint
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isScanning = true, error = null)
            runCatching {
                profileRepository.analyzeAndSaveProfile(proportionHint = propHint)
            }.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    step = 2,
                    statusBanner = "Your personal Style DNA is ready!"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    error = err.message ?: "Could not scan photos. Try adding clear natural-light photos."
                )
            }
        }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            profileRepository.markOnboardingCompleted()
            analyticsManager?.trackEvent("onboarding_completed")
            onDone()
        }
    }

    class Factory(
        private val profileRepository: ProfileRepository,
        private val analyticsManager: AnalyticsAndFeedbackManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            OnboardingViewModel(profileRepository, analyticsManager) as T
    }
}
