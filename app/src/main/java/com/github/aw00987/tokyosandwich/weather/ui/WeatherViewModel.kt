package com.github.aw00987.tokyosandwich.weather.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.aw00987.tokyosandwich.weather.data.FoundPlace
import com.github.aw00987.tokyosandwich.weather.data.PlaceSearch
import com.github.aw00987.tokyosandwich.weather.data.PlaceWeather
import com.github.aw00987.tokyosandwich.weather.data.WeatherConfig
import com.github.aw00987.tokyosandwich.weather.data.WeatherError
import com.github.aw00987.tokyosandwich.weather.data.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the weather pages show; [weather] is the selected place's, without what is too old. */
data class WeatherUiState(
    val config: WeatherConfig,
    val weather: PlaceWeather,
    val refreshing: Boolean,
    val error: WeatherError?,
)

/** A place search's state. */
sealed interface SearchState {
    data object Idle : SearchState
    data object Running : SearchState
    data object Failed : SearchState
    data class Found(val places: List<FoundPlace>) : SearchState
}

/** Changes to the places and the key run in [appScope], so closing the page does not stop them. */
class WeatherViewModel(
    private val repository: WeatherRepository,
    private val search: PlaceSearch,
    private val appScope: CoroutineScope,
) : ViewModel() {
    private val minutes = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    /** Null while the files are being read. */
    val state: StateFlow<WeatherUiState?> = combine(
        repository.config, repository.weather, repository.refreshing, repository.error, minutes,
    ) { config, weather, refreshing, error, _ ->
        WeatherUiState(
            config,
            (weather[config.selected?.id] ?: PlaceWeather()).freshAt(System.currentTimeMillis()),
            refreshing,
            error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _found = MutableStateFlow<SearchState>(SearchState.Idle)
    val found: StateFlow<SearchState> = _found.asStateFlow()
    private var searching: Job? = null

    /** The forecast page shows the selected place: fetches what is no longer recent. */
    fun shown() {
        appScope.launch { repository.refresh(RECENT_MS) }
    }

    fun refresh() {
        appScope.launch { repository.refresh() }
    }

    /** Fetches the place's current weather too: the settings page and the widget need no forecast. */
    fun select(id: Long) {
        appScope.launch {
            repository.select(id)
            repository.refreshCurrent(RECENT_MS)
        }
    }

    fun remove(id: Long) {
        appScope.launch {
            repository.removePlace(id)
            repository.refreshCurrent(RECENT_MS)
        }
    }

    fun add(name: String, place: FoundPlace) {
        clearSearch()
        appScope.launch {
            repository.addPlace(name, place)
            repository.refresh(RECENT_MS)
        }
    }

    fun saveKey(key: String) {
        appScope.launch {
            repository.saveKey(key)
            if (key.isNotBlank()) repository.refresh(RECENT_MS)
        }
    }

    fun search(query: String) {
        searching?.cancel()
        _found.value = SearchState.Running
        searching = viewModelScope.launch {
            _found.value = try {
                SearchState.Found(search.find(query))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SearchState.Failed
            }
        }
    }

    fun clearSearch() {
        searching?.cancel()
        _found.value = SearchState.Idle
    }

    private companion object {
        const val RECENT_MS = 15 * 60 * 1000L
    }
}
