package com.example.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenMeteoApi {

    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("timezone") timezone: String = DEFAULT_TIMEZONE,
        @Query("forecast_days") forecastDays: Int = DEFAULT_FORECAST_DAYS,
        @Query("temperature_unit") temperatureUnit: String = DEFAULT_TEMPERATURE_UNIT,
        @Query("wind_speed_unit") windSpeedUnit: String = DEFAULT_WIND_SPEED_UNIT,
        @Query("precipitation_unit") precipitationUnit: String = DEFAULT_PRECIPITATION_UNIT,
        @Query("current") current: String = CURRENT_VARIABLES,
        @Query("hourly") hourly: String = HOURLY_VARIABLES,
        @Query("daily") daily: String = DAILY_VARIABLES
    ): Response<WeatherResponseDto>

    companion object {
        const val BASE_URL = "https://api.open-meteo.com/"
        const val DEFAULT_TIMEZONE = "America/La_Paz"
        const val DEFAULT_FORECAST_DAYS = 7
        const val DEFAULT_TEMPERATURE_UNIT = "celsius"
        const val DEFAULT_WIND_SPEED_UNIT = "kmh"
        const val DEFAULT_PRECIPITATION_UNIT = "mm"

        const val CURRENT_VARIABLES =
            "temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,rain,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m"

        const val HOURLY_VARIABLES =
            "temperature_2m,relative_humidity_2m,precipitation_probability,precipitation,wind_speed_10m,wind_gusts_10m"

        const val DAILY_VARIABLES =
            "temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,et0_fao_evapotranspiration,sunrise,sunset,weather_code"
    }
}
