package com.fitvault.app.di

import android.content.Context
import com.fitvault.app.AppConfig
import com.fitvault.app.data.analytics.AnalyticsAndFeedbackManager
import com.fitvault.app.data.local.db.FitVaultDatabase
import com.fitvault.app.data.local.prefs.SecureApiKeyStore
import com.fitvault.app.data.local.storage.ImageStorageManager
import com.fitvault.app.data.ml.OnDeviceVisionAnalyzer
import com.fitvault.app.data.ml.SubjectSegmentationHelper
import com.fitvault.app.data.pro.ProManager
import com.fitvault.app.data.remote.gemini.GeminiApiService
import com.fitvault.app.data.remote.gemini.GeminiClient
import com.fitvault.app.data.remote.gemini.GeminiJsonParser
import com.fitvault.app.data.remote.weather.OpenMeteoApiService
import com.fitvault.app.data.remote.weather.OpenMeteoGeocodingService
import com.fitvault.app.data.remote.weather.WeatherRepository
import com.fitvault.app.data.remote.update.AppUpdateChecker
import com.fitvault.app.data.repository.CalendarRepository
import com.fitvault.app.data.repository.ClosetRepository
import com.fitvault.app.data.repository.ProfileRepository
import com.fitvault.app.data.repository.ShoppingRepository
import com.fitvault.app.data.repository.StudioRepository
import com.fitvault.app.data.repository.StylistRepository
import com.fitvault.app.domain.engine.OfflineStylistEngine
import com.fitvault.app.domain.engine.WardrobeFilterEngine
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.flow.firstOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: FitVaultDatabase by lazy { FitVaultDatabase.getInstance(appContext) }
    val apiKeyStore: SecureApiKeyStore by lazy { SecureApiKeyStore(appContext) }
    val imageStorage: ImageStorageManager by lazy { ImageStorageManager(appContext) }
    val onDeviceVisionAnalyzer: OnDeviceVisionAnalyzer by lazy { OnDeviceVisionAnalyzer(appContext, imageStorage) }
    val segmentationHelper: SubjectSegmentationHelper by lazy {
        SubjectSegmentationHelper(
            storage = imageStorage,
            orientationPredictor = { bmp -> onDeviceVisionAnalyzer.predictUprightRotationDegrees(bmp) }
        )
    }
    val filterEngine: WardrobeFilterEngine by lazy { WardrobeFilterEngine() }
    val offlineStylistEngine: OfflineStylistEngine by lazy { OfflineStylistEngine() }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    private val converterFactory by lazy {
        GeminiJsonParser.json.asConverterFactory("application/json".toMediaType())
    }

    private val geminiApiService: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.GEMINI_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(converterFactory)
            .build()
            .create(GeminiApiService::class.java)
    }

    private val openMeteoApiService: OpenMeteoApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.OPEN_METEO_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(converterFactory)
            .build()
            .create(OpenMeteoApiService::class.java)
    }

    private val openMeteoGeocodingService: OpenMeteoGeocodingService by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.OPEN_METEO_GEOCODING_URL)
            .client(okHttpClient)
            .addConverterFactory(converterFactory)
            .build()
            .create(OpenMeteoGeocodingService::class.java)
    }

    val geminiClient: GeminiClient by lazy {
        GeminiClient(
            apiService = geminiApiService,
            keyStore = apiKeyStore,
            imageStorage = imageStorage
        )
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(
            context = appContext,
            weatherApi = openMeteoApiService,
            geocodingApi = openMeteoGeocodingService,
            weatherCacheDao = database.weatherCacheDao(),
            userProfileDao = database.userProfileDao(),
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext)
        )
    }

    val profileRepository: ProfileRepository by lazy {
        ProfileRepository(
            userProfileDao = database.userProfileDao(),
            cooldownRuleDao = database.cooldownRuleDao(),
            imageStorage = imageStorage,
            visionAnalyzer = onDeviceVisionAnalyzer
        )
    }

    val closetRepository: ClosetRepository by lazy {
        ClosetRepository(
            clothingItemDao = database.clothingItemDao(),
            segmentationHelper = segmentationHelper,
            imageStorage = imageStorage,
            visionAnalyzer = onDeviceVisionAnalyzer
        )
    }

    val stylistRepository: StylistRepository by lazy {
        StylistRepository(
            userProfileDao = database.userProfileDao(),
            clothingItemDao = database.clothingItemDao(),
            cooldownRuleDao = database.cooldownRuleDao(),
            outfitDao = database.outfitDao(),
            wearLogDao = database.wearLogDao(),
            weatherRepository = weatherRepository,
            filterEngine = filterEngine,
            offlineStylistEngine = offlineStylistEngine,
            imageStorage = imageStorage
        )
    }

    val calendarRepository: CalendarRepository by lazy {
        CalendarRepository(
            wearLogDao = database.wearLogDao(),
            clothingItemDao = database.clothingItemDao(),
            filterEngine = filterEngine
        )
    }

    val shoppingRepository: ShoppingRepository by lazy {
        ShoppingRepository(
            shoppingDao = database.shoppingDao(),
            clothingItemDao = database.clothingItemDao(),
            userProfileDao = database.userProfileDao(),
            geminiClient = geminiClient
        )
    }

    val analyticsManager: AnalyticsAndFeedbackManager by lazy {
        AnalyticsAndFeedbackManager(appContext, okHttpClient)
    }

    val appUpdateChecker: AppUpdateChecker by lazy {
        AppUpdateChecker(appContext, okHttpClient)
    }

    val proManager: ProManager by lazy {
        ProManager(appContext, okHttpClient) { analyticsManager.installId }
    }

    suspend fun pruneStorageAndCaches() {
        runCatching {
            val active = HashSet<String>(128)
            database.clothingItemDao().getAll().forEach { item ->
                if (item.originalImagePath.isNotBlank()) active.add(item.originalImagePath)
                if (item.cutoutImagePath.isNotBlank()) active.add(item.cutoutImagePath)
            }
            database.userProfileDao().getProfile()?.fullBodyImagePaths?.forEach { p ->
                if (p.isNotBlank()) active.add(p)
            }
            database.wearLogDao().getSince(0L).forEach { log ->
                log.tryOnImagePath?.takeIf { it.isNotBlank() }?.let { active.add(it) }
            }
            database.outfitDao().getAll().forEach { outfit ->
                outfit.tryOnImagePath?.takeIf { it.isNotBlank() }?.let { active.add(it) }
            }
            database.mirrorCheckDao().observeAll().firstOrNull().orEmpty().forEach { mc ->
                if (mc.imagePath.isNotBlank()) active.add(mc.imagePath)
            }
            database.hairstyleCheckDao().observeAll().firstOrNull().orEmpty().forEach { hc ->
                if (hc.imagePath.isNotBlank()) active.add(hc.imagePath)
                active.addAll(hc.imagePaths.filter { it.isNotBlank() })
            }
            imageStorage.pruneStaleFilesAndOrphans(active)
        }
    }

    val studioRepository: StudioRepository by lazy {
        StudioRepository(
            mirrorCheckDao = database.mirrorCheckDao(),
            packingPlanDao = database.packingPlanDao(),
            hairstyleCheckDao = database.hairstyleCheckDao(),
            clothingItemDao = database.clothingItemDao(),
            userProfileDao = database.userProfileDao(),
            weatherRepository = weatherRepository,
            imageStorage = imageStorage,
            geminiClient = geminiClient
        )
    }
}
