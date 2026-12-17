package com.fitvault.app.data.repository

import android.net.Uri
import com.fitvault.app.data.local.db.CooldownRuleDao
import com.fitvault.app.data.local.db.CooldownRuleEntity
import com.fitvault.app.data.local.db.UserProfileDao
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.ml.OnDeviceVisionAnalyzer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ProfileRepository(
    private val userProfileDao: UserProfileDao,
    private val cooldownRuleDao: CooldownRuleDao,
    private val imageStorage: ImageStorageManager,
    private val visionAnalyzer: OnDeviceVisionAnalyzer
) {
    private val profileMutex = Mutex()

    fun observeProfile(): Flow<UserProfileEntity> =
        userProfileDao.observeProfile().map { it ?: UserProfileEntity() }

    fun observeCooldownRules(): Flow<List<CooldownRuleEntity>> =
        cooldownRuleDao.observeAll().map { list ->
            list.ifEmpty { CooldownRuleEntity.defaultRules() }
        }

    suspend fun getOrCreateProfile(): UserProfileEntity {
        val existing = userProfileDao.getProfile()
        if (existing != null) return existing
        val fresh = UserProfileEntity()
        userProfileDao.upsert(fresh)
        return fresh
    }

    suspend fun ensureDefaultsSeeded() {
        if (userProfileDao.getProfile() == null) {
            userProfileDao.upsert(UserProfileEntity())
        }
        if (cooldownRuleDao.getAll().isEmpty()) {
            cooldownRuleDao.upsertAll(CooldownRuleEntity.defaultRules())
        }
    }

    suspend fun addReferencePhotos(uris: List<Uri>): UserProfileEntity = profileMutex.withLock {
        val current = getOrCreateProfile()
        val updatedPaths = current.fullBodyImagePaths.toMutableList()
        for (uri in uris) {
            if (updatedPaths.size >= 3) break
            val saved = imageStorage.saveProfilePhotoFromUri(uri)
            if (saved != null) updatedPaths.add(saved)
        }
        val updated = current.copy(fullBodyImagePaths = updatedPaths)
        userProfileDao.upsert(updated)
        updated
    }

    suspend fun removeReferencePhoto(path: String): UserProfileEntity = profileMutex.withLock {
        val current = getOrCreateProfile()
        imageStorage.deleteFileQuietly(path)
        val updated = current.copy(
            fullBodyImagePaths = current.fullBodyImagePaths.filterNot { it == path }
        )
        userProfileDao.upsert(updated)
        updated
    }

    suspend fun analyzeAndSaveProfile(proportionHint: String? = null): UserProfileEntity = profileMutex.withLock {
        val current = getOrCreateProfile()
        require(current.fullBodyImagePaths.isNotEmpty()) {
            "Please add 1–3 photos before evaluating your Style DNA."
        }
        val analysis = visionAnalyzer.analyzeUserProfilePhotos(
            imagePaths = current.fullBodyImagePaths,
            styleGender = current.styleGender,
            targetAesthetics = current.targetAesthetics,
            proportionHint = proportionHint,
            ageGroup = current.ageGroup,
            fitPreference = current.fitPreference,
            dailyEnvironment = current.dailyEnvironment,
            climateZone = current.climateZone
        )
        val updated = current.copy(
            skinUndertone = analysis.skinUndertone,
            skinDepthAndContrast = analysis.skinDepthAndContrast,
            bodyShapeAndProportions = analysis.bodyShapeAndProportions,
            faceShape = analysis.faceShape,
            seasonalPalette = analysis.seasonalPalette,
            bestColors = analysis.bestColors,
            colorsToAvoid = analysis.colorsToAvoid,
            flatteringSilhouettes = analysis.flatteringSilhouettes,
            aiStyleSummary = analysis.aiStyleSummary,
            profileAnalyzedAt = System.currentTimeMillis(),
            onboardingCompleted = current.onboardingCompleted
        )
        userProfileDao.upsert(updated)
        updated
    }

    suspend fun updateProfileDetails(transform: (UserProfileEntity) -> UserProfileEntity) = profileMutex.withLock {
        val current = getOrCreateProfile()
        userProfileDao.upsert(transform(current))
    }

    suspend fun updateCooldownRule(category: String, days: Int) {
        cooldownRuleDao.upsert(CooldownRuleEntity(category, days.coerceIn(0, 60)))
    }

    suspend fun markOnboardingCompleted() = profileMutex.withLock {
        val current = getOrCreateProfile()
        userProfileDao.upsert(current.copy(onboardingCompleted = true))
    }
}
