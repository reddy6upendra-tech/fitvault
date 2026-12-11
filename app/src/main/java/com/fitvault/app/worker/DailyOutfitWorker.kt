package com.fitvault.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fitvault.app.FitVaultApp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

class DailyOutfitWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FitVaultApp ?: return Result.failure()
        val container = app.container
        val profile = container.profileRepository.getOrCreateProfile()

        return try {
            if (profile.morningNotificationEnabled) {
                val weather = container.weatherRepository.getFreshOrCachedWeather(forceRefresh = true)
                val dayOfWeek = LocalDate.now().dayOfWeek
                val occasion = if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
                    "Casual Hangout"
                } else {
                    profile.weekdayOccasion.ifBlank { "College Daily" }
                }

                val outfits = runCatching {
                    container.stylistRepository.generateOutfits(
                        occasion = occasion,
                        customPrompt = "Morning auto-styled look for today",
                        includeCooldownItems = false,
                        outfitCount = 1,
                        clearPreviousUnpinned = false
                    )
                }.getOrNull()

                val topOutfit = outfits?.firstOrNull()
                if (topOutfit != null) {
                    val itemsById = container.closetRepository.getAllItems().associateBy { it.id }
                    val itemNames = topOutfit.itemIds.mapNotNull { itemsById[it]?.name }.take(3).joinToString(" + ")
                    val weatherPrefix = weather?.let {
                        "${it.currentTempC.roundToInt()}°C ${it.conditionLabel}: "
                    } ?: ""
                    NotificationHelper.showDailyOutfitNotification(
                        context = applicationContext,
                        title = "Today's Fit Ready — ${topOutfit.title}",
                        body = "$weatherPrefix$itemNames",
                        outfitId = topOutfit.id
                    )
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        } finally {
            if (profile.morningNotificationEnabled) {
                NotificationHelper.scheduleNextDailyRun(
                    context = applicationContext,
                    enabled = true,
                    hour = profile.notificationHour,
                    minute = profile.notificationMinute
                )
            }
        }
    }
}
