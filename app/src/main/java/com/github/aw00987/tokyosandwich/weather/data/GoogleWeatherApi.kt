package com.github.aw00987.tokyosandwich.weather.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Google refused a request; [message] is its explanation (in English). */
class WeatherApiException(val code: Int, message: String) : IOException(message)

/**
 * Client for the Google Weather API (https://developers.google.com/maps/documentation/weather), called with the user's
 * own API key. For Japan its data comes from Weathernews.
 */
class GoogleWeatherApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun current(key: String, place: Place, language: String, now: Long): CurrentWeather =
        parseCurrent(get("currentConditions:lookup", key, place, language), now)

    /** The next 24 hours and 7 days: two requests. */
    suspend fun forecast(key: String, place: Place, language: String, now: Long): Forecast =
        Forecast(
            hours = parseHours(
                get("forecast/hours:lookup", key, place, language, "hours" to "24", "pageSize" to "24")
            ),
            days = parseDays(
                get("forecast/days:lookup", key, place, language, "days" to "7", "pageSize" to "7")
            ),
            at = now,
        )

    private suspend fun get(
        path: String,
        key: String,
        place: Place,
        language: String,
        vararg query: Pair<String, String>,
    ): String = withContext(Dispatchers.IO) {
        val url = "$BASE/$path".toHttpUrl().newBuilder()
            .addQueryParameter("location.latitude", coordinate(place.latitude))
            .addQueryParameter("location.longitude", coordinate(place.longitude))
            .addQueryParameter("languageCode", language)
            .apply { query.forEach { (name, value) -> addQueryParameter(name, value) } }
            .build()
        // The key goes in a header, so it is in no URL.
        val request = Request.Builder().url(url).header("X-Goog-Api-Key", key).build()
        client.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                throw WeatherApiException(response.code, errorMessage(body) ?: "HTTP ${response.code}")
            }
            body
        }
    }

    companion object {
        private const val BASE = "https://weather.googleapis.com/v1"
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        /** Four decimals are about 10 m, far finer than the forecast. */
        private fun coordinate(value: Double) = "%.4f".format(Locale.ROOT, value)

        internal fun parseCurrent(body: String, now: Long): CurrentWeather {
            val dto = json.decodeFromString<CurrentDto>(body)
            return CurrentWeather(
                icon = weatherIconOf(dto.weatherCondition.type, dto.isDaytime),
                description = dto.weatherCondition.description.text,
                temperature = dto.temperature?.degrees ?: throw IOException("No temperature"),
                at = now,
            )
        }

        internal fun parseHours(body: String): List<HourWeather> =
            json.decodeFromString<HoursDto>(body).forecastHours.mapNotNull { hour ->
                HourWeather(
                    hour = hour.displayDateTime.hours,
                    icon = weatherIconOf(hour.weatherCondition.type, hour.isDaytime),
                    temperature = hour.temperature?.degrees ?: return@mapNotNull null,
                    rainPercent = hour.precipitation.probability.percent,
                    start = Instant.parse(hour.interval.startTime).toEpochMilli(),
                )
            }

        internal fun parseDays(body: String): List<DayWeather> =
            json.decodeFromString<DaysDto>(body).forecastDays.mapNotNull { day ->
                // Japan and South Korea have the whole day, everywhere else day and night.
                val part = day.fullDayForecast ?: day.daytimeForecast ?: day.nighttimeForecast
                DayWeather(
                    date = with(day.displayDate) { LocalDate.of(year, month, this.day) }.toString(),
                    icon = weatherIconOf(part?.weatherCondition?.type.orEmpty(), daytime = true),
                    min = day.minTemperature?.degrees ?: return@mapNotNull null,
                    max = day.maxTemperature?.degrees ?: return@mapNotNull null,
                )
            }

        internal fun errorMessage(body: String): String? =
            runCatching { json.decodeFromString<ErrorDto>(body).error.message }.getOrNull()
                ?.takeIf { it.isNotBlank() }
    }
}

// The parts of the answers the app uses. Google leaves out fields that are zero or false, hence the defaults.

@Serializable
private data class CurrentDto(
    val isDaytime: Boolean = false,
    val weatherCondition: ConditionDto = ConditionDto(),
    val temperature: TemperatureDto? = null,
)

@Serializable
private data class HoursDto(val forecastHours: List<HourDto> = emptyList())

@Serializable
private data class HourDto(
    val interval: IntervalDto,
    val displayDateTime: DateTimeDto = DateTimeDto(),
    val isDaytime: Boolean = false,
    val weatherCondition: ConditionDto = ConditionDto(),
    val temperature: TemperatureDto? = null,
    val precipitation: PrecipitationDto = PrecipitationDto(),
)

@Serializable
private data class DaysDto(val forecastDays: List<DayDto> = emptyList())

@Serializable
private data class DayDto(
    val displayDate: DateDto,
    val fullDayForecast: PartDto? = null,
    val daytimeForecast: PartDto? = null,
    val nighttimeForecast: PartDto? = null,
    val minTemperature: TemperatureDto? = null,
    val maxTemperature: TemperatureDto? = null,
)

@Serializable
private data class PartDto(val weatherCondition: ConditionDto = ConditionDto())

@Serializable
private data class ConditionDto(val type: String = "", val description: TextDto = TextDto())

@Serializable
private data class TextDto(val text: String = "")

@Serializable
private data class TemperatureDto(val degrees: Double = 0.0)

@Serializable
private data class PrecipitationDto(val probability: ProbabilityDto = ProbabilityDto())

@Serializable
private data class ProbabilityDto(val percent: Int = 0)

@Serializable
private data class IntervalDto(val startTime: String)

@Serializable
private data class DateTimeDto(val hours: Int = 0)

@Serializable
private data class DateDto(val year: Int, val month: Int, val day: Int)

@Serializable
private data class ErrorDto(val error: ErrorBodyDto)

@Serializable
private data class ErrorBodyDto(val message: String = "")
