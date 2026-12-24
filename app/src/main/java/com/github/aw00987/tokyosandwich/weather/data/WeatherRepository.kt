package com.github.aw00987.tokyosandwich.weather.data

import androidx.datastore.core.DataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Why the last refresh brought nothing. */
sealed interface WeatherError {
    data object NoKey : WeatherError

    /** Google refused; [message] says why (wrong key, API not enabled, no billing, over the quota). */
    data class Refused(val message: String) : WeatherError

    data object Offline : WeatherError
}

/**
 * The places and their weather. The widget only needs the current weather of the selected place
 * ([refreshCurrent], one request); the forecast page also needs the forecast ([refresh], up to three). [onChanged] is
 * called after every change the widget may show.
 */
class WeatherRepository(
    private val api: GoogleWeatherApi,
    private val configStore: DataStore<WeatherConfig>,
    private val cacheStore: DataStore<WeatherCache>,
    private val language: () -> String,
    private val onChanged: suspend () -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val config: Flow<WeatherConfig> = configStore.data
    val weather: Flow<Map<Long, PlaceWeather>> = cacheStore.data.map { it.places }

    private val mutex = Mutex()
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _error = MutableStateFlow<WeatherError?>(null)
    val error: StateFlow<WeatherError?> = _error.asStateFlow()

    suspend fun currentConfig(): WeatherConfig = configStore.data.first()

    /** The weather of the selected place that can still be shown. */
    suspend fun shownNow(): PlaceWeather? =
        currentConfig().selected?.let { cacheStore.data.first().places[it.id]?.freshAt(now()) }

    suspend fun saveKey(key: String) {
        configStore.updateData { it.copy(apiKey = key.trim().ifEmpty { null }) }
        _error.value = null
        onChanged()
    }

    suspend fun addPlace(name: String, found: FoundPlace) = change { it.plus(name, found) }

    suspend fun select(id: Long) = change { it.select(id) }

    suspend fun removePlace(id: Long) {
        change { it.minus(id) }
        cacheStore.updateData { it.copy(places = it.places - id) }
    }

    private suspend fun change(transform: (WeatherConfig) -> WeatherConfig) {
        configStore.updateData(transform)
        onChanged()
    }

    /** Fetches the selected place's current weather if it is older than [maxAge]. */
    suspend fun refreshCurrent(maxAge: Long = 0) = refresh(maxAge, withForecast = false)

    /** Fetches what is older than [maxAge] of the selected place's weather and forecast. */
    suspend fun refresh(maxAge: Long = 0) = refresh(maxAge, withForecast = true)

    private suspend fun refresh(maxAge: Long, withForecast: Boolean) = mutex.withLock {
        val config = currentConfig()
        val place = config.selected ?: return@withLock
        val key = config.apiKey
        if (key == null) {
            _error.value = WeatherError.NoKey
            return@withLock
        }
        _refreshing.value = true
        try {
            val saved = cacheStore.data.first().places[place.id] ?: PlaceWeather()
            if (saved.current.isOlderThan(maxAge)) {
                val current = api.current(key, place, language(), now())
                save(place) { it.copy(current = current) }
            }
            if (withForecast && saved.forecast.isOlderThan(maxAge)) {
                val forecast = api.forecast(key, place, language(), now())
                save(place) { it.copy(forecast = forecast) }
            }
            _error.value = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: WeatherApiException) {
            _error.value = WeatherError.Refused(e.message.orEmpty())
        } catch (_: Exception) {
            _error.value = WeatherError.Offline
        } finally {
            _refreshing.value = false
        }
        onChanged()
    }

    private fun CurrentWeather?.isOlderThan(age: Long) = this == null || now() - at !in 0 until age
    private fun Forecast?.isOlderThan(age: Long) = this == null || now() - at !in 0 until age

    /** Saves what was fetched for [place], unless it was deleted meanwhile. */
    private suspend fun save(place: Place, transform: (PlaceWeather) -> PlaceWeather) {
        if (currentConfig().places.none { it.id == place.id }) return
        cacheStore.updateData {
            it.copy(places = it.places + (place.id to transform(it.places[place.id] ?: PlaceWeather())))
        }
    }
}
