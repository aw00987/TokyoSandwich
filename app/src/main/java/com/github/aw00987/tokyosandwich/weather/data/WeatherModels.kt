package com.github.aw00987.tokyosandwich.weather.data

import kotlinx.serialization.Serializable

/** A place whose weather the user wants, under the user's own [name] (home, office). */
@Serializable
data class Place(
    val id: Long,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
)

/** What the user set up for the weather: the Google API key, the places, and the one the widget shows. */
@Serializable
data class WeatherConfig(
    val apiKey: String? = null,
    val places: List<Place> = emptyList(),
    val selectedId: Long? = null,
    val nextId: Long = 1,
) {
    /** The default place: the one on the widget. */
    val selected: Place? get() = places.firstOrNull { it.id == selectedId } ?: places.firstOrNull()

    /** Adds a place and selects it. */
    fun plus(name: String, found: FoundPlace): WeatherConfig = copy(
        places = places + Place(nextId, name, found.address, found.latitude, found.longitude),
        selectedId = nextId,
        nextId = nextId + 1,
    )

    fun minus(id: Long): WeatherConfig {
        val left = places.filter { it.id != id }
        return copy(
            places = left,
            selectedId = if (selected?.id == id) left.firstOrNull()?.id else selectedId,
        )
    }

    fun select(id: Long): WeatherConfig =
        if (places.any { it.id == id }) copy(selectedId = id) else this
}

/** A search result that can become a [Place]. */
data class FoundPlace(val address: String, val latitude: Double, val longitude: Double)

/** The pictures the app has for weather. */
enum class WeatherIcon { Clear, ClearNight, Partly, PartlyNight, Cloudy, Rain, Snow, Thunder, Fog }

@Serializable
data class CurrentWeather(
    val icon: WeatherIcon,
    val description: String,
    val temperature: Double,
    /** When it was fetched, in epoch milliseconds. */
    val at: Long,
)

@Serializable
data class HourWeather(
    /** Hour of the day at the place, 0 to 23. */
    val hour: Int,
    val icon: WeatherIcon,
    val temperature: Double,
    val rainPercent: Int,
    /** When this hour starts, in epoch milliseconds. */
    val start: Long,
)

@Serializable
data class DayWeather(
    /** The date at the place, ISO-8601. */
    val date: String,
    val icon: WeatherIcon,
    val min: Double,
    val max: Double,
)

@Serializable
data class Forecast(
    val hours: List<HourWeather>,
    val days: List<DayWeather>,
    /** When it was fetched, in epoch milliseconds. */
    val at: Long,
)

/** The last weather fetched for one place. */
@Serializable
data class PlaceWeather(val current: CurrentWeather? = null, val forecast: Forecast? = null) {
    /** Without what is too old to be shown at [now]. */
    fun freshAt(now: Long): PlaceWeather = PlaceWeather(
        current?.takeIf { now - it.at in 0 until WEATHER_MAX_AGE_MS },
        forecast?.takeIf { now - it.at in 0 until WEATHER_MAX_AGE_MS },
    )
}

/** Weather older than this is not shown any more. */
const val WEATHER_MAX_AGE_MS = 60 * 60 * 1000L

/**
 * The picture for a condition [type] of the Google Weather API. Its many types for Japan tell how a day goes
 * (`CLOUDY_WITH_RAIN_LATER`), so what matters most in the name decides: thunder, then snow or rain, then the sky.
 */
fun weatherIconOf(type: String, daytime: Boolean): WeatherIcon = when {
    "THUNDER" in type || "LIGHTNING" in type -> WeatherIcon.Thunder
    "RAIN_AS_MAIN" in type || "MAIN_CONSTITUENT_RAIN" in type || type.startsWith("RAIN") -> WeatherIcon.Rain
    listOf("SNOW", "SLEET", "HAIL").any { it in type } -> WeatherIcon.Snow
    "RAIN" in type || "SHOWER" in type -> WeatherIcon.Rain
    type.startsWith("FOG") -> WeatherIcon.Fog
    type == "PARTLY_CLOUDY" || type == "MOSTLY_CLEAR" || ("CLEAR" in type && "CLOUD" in type) ->
        if (daytime) WeatherIcon.Partly else WeatherIcon.PartlyNight

    "CLEAR" in type || type == "VERY_HOT" ->
        if (daytime) WeatherIcon.Clear else WeatherIcon.ClearNight

    else -> WeatherIcon.Cloudy
}
