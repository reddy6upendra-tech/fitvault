package com.fitvault.app.data.remote.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.core.content.ContextCompat
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.db.UserProfileDao
import com.fitvault.app.data.local.db.WeatherCacheDao
import com.fitvault.app.data.local.db.WeatherCacheEntity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

class WeatherRepository(
    context: Context,
    private val weatherApi: OpenMeteoApiService,
    private val geocodingApi: OpenMeteoGeocodingService,
    private val weatherCacheDao: WeatherCacheDao,
    private val userProfileDao: UserProfileDao,
    private val fusedLocationClient: FusedLocationProviderClient
) {
    private val appContext = context.applicationContext

    fun observeCachedWeather(): Flow<WeatherCacheEntity?> = weatherCacheDao.observeWeather()

    suspend fun getFreshOrCachedWeather(forceRefresh: Boolean = false): WeatherCacheEntity? {
        val cached = weatherCacheDao.getWeather()
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && (now - cached.fetchedAtMillis) < AppConfig.WEATHER_CACHE_TTL_MS) {
            return cached
        }

        val coords = resolveCoordinates() ?: return cached
        val (lat, lon, fallbackCityName) = coords
        return runCatching {
            val response = weatherApi.getForecast(latitude = lat, longitude = lon, forecastDays = 1)
            val current = response.current ?: return cached
            val high = response.daily?.temperature2mMax?.firstOrNull() ?: current.temperature2m
            val low = response.daily?.temperature2mMin?.firstOrNull() ?: current.temperature2m
            val precipMax = response.daily?.precipitationProbabilityMax?.firstOrNull()
                ?: current.precipitationProbability
            val resolvedCity = fallbackCityName ?: resolveCityName(lat, lon) ?: "Local Area"

            val entity = WeatherCacheEntity(
                id = 1,
                cityName = resolvedCity,
                latitude = lat,
                longitude = lon,
                currentTempC = current.temperature2m,
                highTempC = high,
                lowTempC = low,
                humidityPercent = current.relativeHumidity2m,
                precipProbabilityPercent = maxOf(current.precipitationProbability, precipMax),
                weatherCode = current.weatherCode,
                conditionLabel = wmoCodeToLabel(current.weatherCode),
                fetchedAtMillis = now
            )
            weatherCacheDao.upsert(entity)
            entity
        }.getOrElse {
            cached
        }
    }

    suspend fun searchCities(query: String): List<GeocodingResultDto> {
        if (query.trim().length < 2) return emptyList()
        return runCatching {
            geocodingApi.searchCity(query.trim()).results
        }.getOrDefault(emptyList())
    }

    suspend fun fetchDestinationForecastSummary(cityName: String, days: Int): String? {
        val city = searchCities(cityName).firstOrNull() ?: return null
        return runCatching {
            val forecast = weatherApi.getForecast(
                latitude = city.latitude,
                longitude = city.longitude,
                forecastDays = days.coerceIn(1, 14)
            )
            val highs = forecast.daily?.temperature2mMax.orEmpty()
            val lows = forecast.daily?.temperature2mMin.orEmpty()
            val precip = forecast.daily?.precipitationProbabilityMax.orEmpty()
            val codes = forecast.daily?.weatherCode.orEmpty()
            val avgHigh = if (highs.isNotEmpty()) highs.average().roundToInt() else 25
            val avgLow = if (lows.isNotEmpty()) lows.average().roundToInt() else 17
            val maxRain = precip.maxOrNull() ?: 0
            val dominantCondition = codes.firstOrNull()?.let(::wmoCodeToLabel) ?: "Mild"
            "${city.displayName()}: $dominantCondition, ${avgLow}°C–${avgHigh}°C, up to $maxRain% rain chance"
        }.getOrNull()
    }

    private suspend fun resolveCoordinates(): Triple<Double, Double, String?>? {
        val profile = userProfileDao.getProfile()
        if (profile != null && !profile.preferGpsForWeather && profile.manualLat != null && profile.manualLon != null) {
            return Triple(profile.manualLat, profile.manualLon, profile.manualCityName)
        }
        if (hasLocationPermission()) {
            val gps = fetchDeviceLocation()
            if (gps != null) {
                return Triple(gps.first, gps.second, null)
            }
        }
        if (profile?.manualLat != null && profile.manualLon != null) {
            return Triple(profile.manualLat, profile.manualLon, profile.manualCityName)
        }
        return null
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchDeviceLocation(): Pair<Double, Double>? {
        return runCatching {
            val cts = CancellationTokenSource()
            val current = fusedLocationClient
                .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                .await()
            if (current != null) {
                current.latitude to current.longitude
            } else {
                val last = fusedLocationClient.lastLocation.await()
                last?.let { it.latitude to it.longitude }
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCityName(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(appContext, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
        }.getOrNull()
    }

    companion object {
        fun wmoCodeToLabel(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Foggy"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 65, 66, 67 -> "Rain"
            71, 73, 75, 77 -> "Snow"
            80, 81, 82 -> "Rain Showers"
            85, 86 -> "Snow Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Mild"
        }
    }
}
