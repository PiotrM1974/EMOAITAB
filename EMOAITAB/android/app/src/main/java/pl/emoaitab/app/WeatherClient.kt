package pl.emoaitab.app

import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.io.IOException
import javax.net.ssl.HttpsURLConnection

class WeatherClient {
    fun fetch(city: String, country: String, day: Int): JSONObject {
        require(day in 0..6 && city.length <= 100 && (country.isEmpty() || country.matches(Regex("[A-Z]{2}"))))
        val name = city.trim().ifEmpty { "Warszawa" }
        val code = if (city.isBlank()) "PL" else country
        val geo = get("https://geocoding-api.open-meteo.com/v1/search?name=" + URLEncoder.encode(name, "UTF-8") +
            "&count=3&language=pl&format=json" + if (code.isEmpty()) "" else "&countryCode=$code")
        val matches = geo.optJSONArray("results") ?: return JSONObject().put("error", "city_not_found").put("requested_city", name)
        if (matches.length() == 0) return JSONObject().put("error", "city_not_found")
        val place = matches.getJSONObject(0)
        val data = get("https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}&longitude=${place.getDouble("longitude")}" +
            "&current=temperature_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,wind_speed_10m_max" +
            "&timezone=auto&forecast_days=7")
        val daily = data.getJSONObject("daily")
        val selected = JSONObject()
        for (field in listOf("time", "weather_code", "temperature_2m_max", "temperature_2m_min", "precipitation_probability_max", "precipitation_sum", "wind_speed_10m_max")) {
            selected.put(field, daily.getJSONArray(field).get(day))
        }
        val current = data.getJSONObject("current")
        val effectCode = if (day == 0) current.getInt("weather_code") else selected.getInt("weather_code")
        val wind = if (day == 0) current.optDouble("wind_speed_10m", 0.0) else selected.optDouble("wind_speed_10m_max", 0.0)
        return JSONObject().put("source", "Open-Meteo").put("source_url", "https://open-meteo.com/")
            .put("location", place.getString("name")).put("country", place.optString("country"))
            .put("region", place.optString("admin1")).put("timezone", data.getString("timezone"))
            .put("current", current).put("current_units", data.getJSONObject("current_units"))
            .put("forecast", selected).put("forecast_units", data.getJSONObject("daily_units"))
            .put("day_offset", day).put("visualEffect", effect(effectCode, wind))
    }
    private fun effect(code: Int, wind: Double): String = when {
        code >= 95 -> "weather-storm"
        code in listOf(71,73,75,77,85,86) -> "weather-snow"
        code in listOf(51,53,55,56,57,61,63,65,66,67,80,81,82) -> "weather-rain"
        wind >= 35 -> "weather-wind"
        code == 0 -> "weather-sun"
        code in 1..2 -> "weather-mixed"
        else -> "weather-clouds"
    }
    private fun get(address: String): JSONObject {
        val connection = URL(address).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            if (connection.responseCode != 200) throw IOException("Weather unavailable")
            return connection.inputStream.use { input ->
                val bytes = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val size = input.read(buffer)
                    if (size < 0) break
                    require(bytes.size() + size <= 131072)
                    bytes.write(buffer, 0, size)
                }
                JSONObject(bytes.toString("UTF-8"))
            }
        } finally { connection.disconnect() }
    }
}
