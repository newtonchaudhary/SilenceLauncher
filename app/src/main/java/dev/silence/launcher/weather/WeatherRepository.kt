package dev.silence.launcher.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class BundledCity(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

data class CachedWeather(
    val cityId: String,
    val cityName: String,
    val temperatureC: Double,
    val windKmh: Double,
    val weatherCode: Int,
    val fetchedAtMillis: Long
)

object BundledCities {
    val cities = listOf(
        BundledCity("kota", "Kota", 25.2138, 75.8648),
        BundledCity("delhi", "New Delhi", 28.6139, 77.2090),
        BundledCity("mumbai", "Mumbai", 19.0760, 72.8777),
        BundledCity("bengaluru", "Bengaluru", 12.9716, 77.5946),
        BundledCity("london", "London", 51.5072, -0.1276),
        BundledCity("tokyo", "Tokyo", 35.6762, 139.6503),
        BundledCity("newyork", "New York", 40.7128, -74.0060),
        BundledCity("berlin", "Berlin", 52.5200, 13.4050)
    )

    fun byId(id: String): BundledCity = cities.firstOrNull { it.id == id } ?: cities.first()
}

object OpenMeteoClient {
    suspend fun fetchCurrentWeather(city: BundledCity): Result<CachedWeather> =
        withContext(Dispatchers.IO) {
            runCatching {
                val endpoint =
                    "https://api.open-meteo.com/v1/forecast?latitude=${city.latitude}&longitude=${city.longitude}&current=temperature_2m,wind_speed_10m,weather_code"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                try {
                    val code = conn.responseCode
                    require(code in 200..299) { "HTTP $code" }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val current = JSONObject(body).getJSONObject("current")
                    CachedWeather(
                        cityId = city.id,
                        cityName = city.name,
                        temperatureC = current.getDouble("temperature_2m"),
                        windKmh = current.getDouble("wind_speed_10m"),
                        weatherCode = current.optInt("weather_code", -1),
                        fetchedAtMillis = System.currentTimeMillis()
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    fun describeCode(code: Int): String = when (code) {
        0 -> "CLEAR"
        1, 2, 3 -> "CLOUDS"
        45, 48 -> "FOG"
        51, 53, 55, 61, 63, 65 -> "RAIN"
        71, 73, 75 -> "SNOW"
        95, 96, 99 -> "STORM"
        else -> "WMO:$code"
    }
}
