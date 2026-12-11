package com.fitvault.app.data.remote.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenMeteoForecastResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val current: CurrentWeatherDto? = null,
    val daily: DailyWeatherDto? = null
)

@Serializable
data class CurrentWeatherDto(
    @SerialName("temperature_2m")
    val temperature2m: Double = 24.0,
    @SerialName("relative_humidity_2m")
    val relativeHumidity2m: Int = 50,
    @SerialName("precipitation_probability")
    val precipitationProbability: Int = 0,
    @SerialName("weather_code")
    val weatherCode: Int = 0
)

@Serializable
data class DailyWeatherDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m_max")
    val temperature2mMax: List<Double> = emptyList(),
    @SerialName("temperature_2m_min")
    val temperature2mMin: List<Double> = emptyList(),
    @SerialName("precipitation_probability_max")
    val precipitationProbabilityMax: List<Int> = emptyList(),
    @SerialName("weather_code")
    val weatherCode: List<Int> = emptyList()
)

@Serializable
data class GeocodingResponse(
    val results: List<GeocodingResultDto> = emptyList()
)

@Serializable
data class GeocodingResultDto(
    val id: Long = 0,
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val country: String? = null,
    val admin1: String? = null
) {
    fun displayName(): String {
        return listOfNotNull(name.takeIf { it.isNotBlank() }, admin1?.takeIf { it.isNotBlank() }, country?.takeIf { it.isNotBlank() })
            .joinToString(", ")
    }
}
