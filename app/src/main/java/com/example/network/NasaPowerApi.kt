package com.example.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface NasaPowerApi {

    @GET("api/temporal/daily/point")
    suspend fun getDailyPoint(
        @Query("parameters") parameters: String = DEFAULT_PARAMETERS,
        @Query("community") community: String = COMMUNITY_AG,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("start") start: String,
        @Query("end") end: String,
        @Query("format") format: String = FORMAT_JSON,
        @Query("time-standard") timeStandard: String = TIME_STANDARD_LST
    ): Response<NasaPowerResponseDto>

    companion object {
        const val BASE_URL = "https://power.larc.nasa.gov/"
        const val COMMUNITY_AG = "AG"
        const val FORMAT_JSON = "JSON"
        const val TIME_STANDARD_LST = "LST"

        /**
         * Parámetros verificados en el catálogo oficial NASA POWER (community=AG):
         * - GWETTOP: Humedad superficial relativa (0-5 cm, fracción 0-1)
         * - GWETROOT: Humedad relativa en zona radicular (0-100 cm, fracción 0-1)
         * - TS: Temperatura superficial del terreno (°C)
         * - ALLSKY_SFC_SW_DWN: Irradiancia solar global diaria (MJ/m^2/día en AG)
         * - PRECTOTCORR: Precipitación diaria corregida (mm/día)
         * - T2M: Temperatura del aire a 2 m (°C)
         * - RH2M: Humedad relativa del aire a 2 m (%)
         */
        const val DEFAULT_PARAMETERS =
            "GWETTOP,GWETROOT,TS,ALLSKY_SFC_SW_DWN,PRECTOTCORR,T2M,RH2M"
    }
}
