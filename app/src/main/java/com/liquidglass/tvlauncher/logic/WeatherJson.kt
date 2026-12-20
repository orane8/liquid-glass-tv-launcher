package com.liquidglass.tvlauncher.logic

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

enum class Sky { Clear, Partly, Cloudy, Fog, Drizzle, Rain, Snow, Storm }

fun skyFor(code: Int): Sky = when (code) {
    0 -> Sky.Clear
    1, 2 -> Sky.Partly
    3 -> Sky.Cloudy
    45, 48 -> Sky.Fog
    51, 53, 55, 56, 57 -> Sky.Drizzle
    61, 63, 65, 66, 67, 80, 81, 82 -> Sky.Rain
    71, 73, 75, 77, 85, 86 -> Sky.Snow
    95, 96, 99 -> Sky.Storm
    else -> Sky.Cloudy
}

fun conditionLabel(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mostly Clear"
    2 -> "Partly Cloudy"
    3 -> "Mostly Cloudy"
    else -> when (skyFor(code)) {
        Sky.Clear -> "Clear"
        Sky.Partly -> "Partly Cloudy"
        Sky.Cloudy -> "Cloudy"
        Sky.Fog -> "Fog"
        Sky.Drizzle -> "Drizzle"
        Sky.Rain -> "Rain"
        Sky.Snow -> "Snow"
        Sky.Storm -> "Thunderstorm"
    }
}

data class ForecastDay(
    val date: String,
    val label: String,
    val code: Int,
    val high: Int,
    val low: Int,
    val condition: String,
    val isToday: Boolean,
)

data class WeatherSnapshot(
    val available: Boolean,
    val tempF: Int?,
    val code: Int?,
    val condition: String,
    val todayHigh: Int?,
    val todayLow: Int?,
    val days: List<ForecastDay>,
    val rawJson: String,
) {
    companion object {
        fun unavailable() = WeatherSnapshot(
            available = false,
            tempF = null,
            code = null,
            condition = "Weather unavailable",
            todayHigh = null,
            todayLow = null,
            days = emptyList(),
            rawJson = "",
        )
    }
}

object WeatherJson {
    const val URL =
        "https://api.open-meteo.com/v1/forecast?latitude=40.9126&longitude=-73.8371&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min&temperature_unit=fahrenheit&timezone=America%2FNew_York&forecast_days=3"

    fun parse(json: String): WeatherSnapshot? {
        val current = extractObject(json, "current") ?: return null
        val daily = extractObject(json, "daily") ?: return null
        val temp = extractNumber(current, "temperature_2m") ?: return null
        val code = extractNumber(current, "weather_code")?.roundToInt() ?: return null
        val dates = extractStrings(extractArray(daily, "time") ?: return null)
        val codes = extractNumbers(extractArray(daily, "weather_code") ?: return null)
        val highs = extractNumbers(extractArray(daily, "temperature_2m_max") ?: return null)
        val lows = extractNumbers(extractArray(daily, "temperature_2m_min") ?: return null)
        val count = minOf(dates.size, codes.size, highs.size, lows.size)
        if (count <= 0) return null
        val days = (0 until count).map { index ->
            val date = dates[index]
            ForecastDay(
                date = date,
                label = dayLabel(date),
                code = codes[index].roundToInt(),
                high = highs[index].roundToInt(),
                low = lows[index].roundToInt(),
                condition = conditionLabel(codes[index].roundToInt()),
                isToday = index == 0,
            )
        }
        return WeatherSnapshot(
            available = true,
            tempF = temp.roundToInt(),
            code = code,
            condition = conditionLabel(code),
            todayHigh = days.first().high,
            todayLow = days.first().low,
            days = days,
            rawJson = json,
        )
    }

    private fun dayLabel(date: String): String = try {
        LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE", Locale.US))
    } catch (_: Exception) {
        date
    }
}

internal fun extractObject(json: String, key: String): String? {
    val token = "\"$key\""
    val startKey = json.indexOf(token)
    if (startKey < 0) return null
    val start = json.indexOf('{', startKey + token.length)
    if (start < 0) return null
    var depth = 0
    for (index in start until json.length) {
        when (json[index]) {
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return json.substring(start, index + 1)
            }
        }
    }
    return null
}

internal fun extractArray(json: String, key: String): String? {
    val token = "\"$key\""
    val startKey = json.indexOf(token)
    if (startKey < 0) return null
    val start = json.indexOf('[', startKey + token.length)
    if (start < 0) return null
    var depth = 0
    for (index in start until json.length) {
        when (json[index]) {
            '[' -> depth++
            ']' -> {
                depth--
                if (depth == 0) return json.substring(start, index + 1)
            }
        }
    }
    return null
}

internal fun extractNumber(json: String, key: String): Double? {
    val match = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").find(json)
    return match?.groupValues?.get(1)?.toDoubleOrNull()
}

internal fun extractStrings(array: String): List<String> =
    Regex("\"([^\"]+)\"").findAll(array).map { it.groupValues[1] }.toList()

internal fun extractNumbers(array: String): List<Double> =
    Regex("-?\\d+(?:\\.\\d+)?").findAll(array).mapNotNull { it.value.toDoubleOrNull() }.toList()
