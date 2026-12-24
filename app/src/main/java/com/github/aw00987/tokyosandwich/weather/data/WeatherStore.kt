package com.github.aw00987.tokyosandwich.weather.data

import android.content.Context
import com.github.aw00987.tokyosandwich.core.data.encryptedDataStore
import com.github.aw00987.tokyosandwich.core.data.jsonDataStore
import com.github.aw00987.tokyosandwich.core.data.privateFile
import kotlinx.serialization.Serializable

/** The last weather of every place, by place id. */
@Serializable
data class WeatherCache(val places: Map<Long, PlaceWeather> = emptyMap())

/**
 * The weather's files: the API key and the places in `weather.enc` (encrypted: they say where the user lives and
 * works), and what was fetched in `weather_cache.json`. Neither is part of an export.
 */
class WeatherStore(context: Context) {
    val config = encryptedDataStore(
        context, "weather.enc", WeatherConfig.serializer(), WeatherConfig(),
    )
    val cache = jsonDataStore(
        privateFile(context, "weather_cache.json"), WeatherCache.serializer(), WeatherCache(),
    )
}
