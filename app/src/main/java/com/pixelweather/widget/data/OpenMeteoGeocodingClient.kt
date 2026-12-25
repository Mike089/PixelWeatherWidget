package com.pixelweather.widget.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import com.pixelweather.widget.util.AppStrings

data class CitySearchResult(
    val name: String,
    val admin1: String?,
    val country: String?,
    val lat: Double,
    val lon: Double
) {
    fun subtitle(): String = listOfNotNull(admin1, country)
        .filter { it.isNotBlank() }
        .joinToString(", ")
}

object OpenMeteoGeocodingClient {
    suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val lang = AppStrings.apiLanguage()
        val endpoint = "https://geocoding-api.open-meteo.com/v1/search" +
            "?name=$encoded&count=5&language=$lang&format=json"

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            requestMethod = "GET"
        }

        val body = try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            return@withContext emptyList()
        } finally {
            conn.disconnect()
        }

        val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
        List(results.length()) { i ->
            val item = results.getJSONObject(i)
            CitySearchResult(
                name = item.getString("name"),
                admin1 = item.optString("admin1").takeIf { it.isNotBlank() },
                country = item.optString("country").takeIf { it.isNotBlank() },
                lat = item.getDouble("latitude"),
                lon = item.getDouble("longitude")
            )
        }
    }
}
