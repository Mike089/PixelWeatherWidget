package com.pixelweather.widget.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object OpenMeteoClient {
    suspend fun fetchHourly(
        city: String,
        lat: Double,
        lon: Double
    ): WidgetWeatherData = withContext(Dispatchers.IO) {
        val endpoint = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&hourly=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability,weather_code,wind_speed_10m,uv_index" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=5&timezone=auto"

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }

        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val root = JSONObject(body)
        val hourly = root.getJSONObject("hourly")
        val temps = hourly.getJSONArray("temperature_2m")
        val feels = hourly.optJSONArray("apparent_temperature")
        val humidities = hourly.optJSONArray("relative_humidity_2m")
        val precipProbs = hourly.optJSONArray("precipitation_probability")
        val codes = hourly.getJSONArray("weather_code")
        val winds = hourly.optJSONArray("wind_speed_10m")
        val uvIndices = hourly.optJSONArray("uv_index")
        val aqiArray = fetchHourlyAqi(lat, lon)

        val nowTime = LocalTime.now()
        val nowHour = nowTime.hour
        val points = (0 until 24).map { h ->
            val temp = Math.round(temps.getDouble(h)).toInt()
            val feel = if (feels != null) Math.round(feels.getDouble(h)).toInt() else temp
            val hum = humidities?.optInt(h, 55) ?: 55
            val prob = precipProbs?.optInt(h, 0) ?: 0
            val wind = if (winds != null) Math.round(winds.getDouble(h)).toInt() else 8
            val uv = if (uvIndices != null) Math.round(uvIndices.optDouble(h, 0.0)).toInt() else 0
            val aqi = aqiArray.getOrElse(h) { 25 }
            val code = codes.getInt(h)
            HourlyWeather(
                hour = h,
                tempC = temp,
                state = WeatherState.fromWmoAndHour(code, h, wind),
                feelsLikeC = feel,
                humidity = hum,
                precipProb = prob,
                windKmh = wind,
                uvIndex = uv,
                aqi = aqi
            )
        }

        val dailyList = mutableListOf<DailyWeather>()
        val dailyObj = root.optJSONObject("daily")
        if (dailyObj != null) {
            val dates = dailyObj.getJSONArray("time")
            val maxTemps = dailyObj.getJSONArray("temperature_2m_max")
            val minTemps = dailyObj.getJSONArray("temperature_2m_min")
            val dailyCodes = dailyObj.getJSONArray("weather_code")
            val dailyPrecip = dailyObj.optJSONArray("precipitation_probability_max")
            val count = minOf(5, dates.length())
            for (i in 0 until count) {
                val dateIso = dates.getString(i)
                val code = dailyCodes.getInt(i)
                dailyList.add(
                    DailyWeather(
                        dateIso = dateIso,
                        dayLabel = WidgetWeatherData.formatDayLabel(dateIso, i),
                        minTempC = Math.round(minTemps.getDouble(i)).toInt(),
                        maxTempC = Math.round(maxTemps.getDouble(i)).toInt(),
                        precipProb = dailyPrecip?.optInt(i, 0) ?: 0,
                        state = WeatherState.fromWmoAndHour(code, 12, 0)
                    )
                )
            }
        }

        WidgetWeatherData(
            city = city,
            currentHour = nowHour,
            selectedHour = nowHour,
            hours = points,
            daily = dailyList,
            updatedAtLabel = nowTime.format(DateTimeFormatter.ofPattern("HH:mm"))
        )
    }

    private fun fetchHourlyAqi(lat: Double, lon: Double): List<Int> {
        return runCatching {
            val endpoint = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=$lat&longitude=$lon&hourly=us_aqi&forecast_days=1&timezone=auto"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).getJSONObject("hourly").getJSONArray("us_aqi")
            List(minOf(24, arr.length())) { i ->
                if (arr.isNull(i)) 25 else arr.optInt(i, 25)
            }
        }.getOrDefault(emptyList())
    }
}
