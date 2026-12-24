package com.github.aw00987.tokyosandwich.weather.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.aw00987.tokyosandwich.R

/** The weather's pages: the forecast, its settings (places and API key), and adding a place. */
enum class WeatherPage { Forecast, Settings, AddPlace }

/** Shows [start] and the weather pages reached from it; [onBack] leaves it. */
@Composable
fun WeatherPages(viewModel: WeatherViewModel, start: WeatherPage, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(start) }
    var addFrom by rememberSaveable { mutableStateOf(start) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val back = {
        when (page) {
            start -> onBack()
            WeatherPage.AddPlace -> {
                viewModel.clearSearch()
                page = addFrom
            }

            else -> page = start
        }
    }
    val addPlace = {
        addFrom = page
        page = WeatherPage.AddPlace
    }
    BackHandler(onBack = back)
    val shown = state ?: return
    when (page) {
        WeatherPage.Forecast -> ForecastScreen(
            state = shown,
            onShown = viewModel::shown,
            onRefresh = viewModel::refresh,
            onSelect = viewModel::select,
            onAddPlace = addPlace,
            onSettings = { page = WeatherPage.Settings },
            onBack = back,
        )

        WeatherPage.Settings -> WeatherSettingsScreen(
            config = shown.config,
            onSelect = viewModel::select,
            onRemove = viewModel::remove,
            onAddPlace = addPlace,
            onSaveKey = viewModel::saveKey,
            onBack = back,
        )

        WeatherPage.AddPlace -> {
            val found by viewModel.found.collectAsStateWithLifecycle()
            AddPlaceScreen(
                taken = shown.config.places.map { it.name },
                found = found,
                onSearch = viewModel::search,
                onAdd = { name, place ->
                    viewModel.add(name, place)
                    page = start
                },
                onBack = back,
            )
        }
    }
}

/** A page with a title, a back button and scrolling content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeatherPageLayout(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            stringResource(R.string.back)
                        )
                    }
                },
                actions = actions,
            )
        },
    ) { padding: PaddingValues ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            content = content,
        )
    }
}
