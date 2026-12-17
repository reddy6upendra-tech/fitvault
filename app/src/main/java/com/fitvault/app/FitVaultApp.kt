package com.fitvault.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.fitvault.app.di.AppContainer
import com.fitvault.app.worker.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

class FitVaultApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannel(this)

        appScope.launch {
            container.profileRepository.ensureDefaultsSeeded()
            container.pruneStorageAndCaches()
            val profile = container.profileRepository.getOrCreateProfile()
            if (profile.morningNotificationEnabled) {
                NotificationHelper.scheduleNextDailyRun(
                    context = this@FitVaultApp,
                    enabled = true,
                    hour = profile.notificationHour,
                    minute = profile.notificationMinute,
                    replaceExisting = false
                )
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.10)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(6L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
