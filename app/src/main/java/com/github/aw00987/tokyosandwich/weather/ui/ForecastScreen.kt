package com.github.aw00987.tokyosandwich.weather.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.ui.theme.TokyoSandwichTheme
import com.github.aw00987.tokyosandwich.weather.data.CurrentWeather
import com.github.aw00987.tokyosandwich.weather.data.DayWeather
import com.github.aw00987.tokyosandwich.weather.data.Forecast
import com.github.aw00987.tokyosandwich.weather.data.HourWeather
import com.github.aw00987.tokyosandwich.weather.data.Place
import com.github.aw00987.tokyosandwich.weather.data.PlaceWeather
import com.github.aw00987.tokyosandwich.weather.data.WeatherConfig
import com.github.aw00987.tokyosandwich.weather.data.WeatherError
import com.github.aw00987.tokyosandwich.weather.data.WeatherIcon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/**
 * The forecast the widget's weather side opens: the places to switch between (the selected one is also the widget's),
 * then that place's weather now, by the hour and by the day. The data's source is named here, at the bottom.
 */
@Composable
fun ForecastScreen(
    state: WeatherUiState,
    onShown: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (Long) -> Unit,
    onAddPlace: () -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val config = state.config
    val selected = config.selected
    LaunchedEffect(selected?.id, config.apiKey) { onShown() }

    WeatherPageLayout(
        title = stringResource(R.string.weather_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = onSettings) {
                Icon(
                    painterResource(R.drawable.ic_settings),
                    stringResource(R.string.weather_settings)
                )
            }
        },
    ) {
        if (selected == null) {
            Text(stringResource(R.string.weather_no_place), Modifier.padding(vertical = 16.dp))
            Button(onClick = onAddPlace) { Text(stringResource(R.string.weather_add_place)) }
            return@WeatherPageLayout
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                config.places.forEach { place ->
                    FilterChip(
                        selected = place.id == selected.id,
                        onClick = { onSelect(place.id) },
                        label = { Text(place.name) },
                    )
                }
            }
            FilledTonalIconButton(onClick = onAddPlace) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.weather_add_place))
            }
        }
        PlaceLine(selected, state, onRefresh)

        if (config.apiKey == null) {
            Text(stringResource(R.string.weather_no_key), Modifier.padding(vertical = 16.dp))
            Button(onClick = onSettings) { Text(stringResource(R.string.weather_settings)) }
            return@WeatherPageLayout
        }
        state.error?.let { ErrorText(it) }
        val forecast = state.weather.forecast
        state.weather.current?.let { CurrentRow(it, forecast?.days?.firstOrNull()) }
        if (forecast != null) {
            HoursCard(forecast.hours)
            Spacer(Modifier.height(12.dp))
            Days(forecast.days)
        }
        if (state.weather.current != null || forecast != null) {
            Text(
                stringResource(R.string.weather_source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
            )
        }
    }
}

/** The selected place's address, when its weather was fetched, and the refresh button. */
@Composable
private fun PlaceLine(place: Place, state: WeatherUiState, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            place.address,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        state.weather.current?.let {
            val time = Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault())
            Text(
                stringResource(
                    R.string.weather_updated,
                    time.format(DateTimeFormatter.ofPattern("H:mm")),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        IconButton(onClick = onRefresh, enabled = !state.refreshing && state.config.apiKey != null) {
            if (state.refreshing) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh))
            }
        }
    }
}

@Composable
private fun ErrorText(error: WeatherError) {
    Text(
        when (error) {
            WeatherError.NoKey -> stringResource(R.string.weather_no_key)
            WeatherError.Offline -> stringResource(R.string.weather_offline)
            is WeatherError.Refused -> stringResource(R.string.weather_refused, error.message)
        },
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun CurrentRow(current: CurrentWeather, today: DayWeather?) {
    Row(
        Modifier.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(painterResource(current.icon.drawable), null, Modifier.size(76.dp))
        Text(formatDegrees(current.temperature), style = MaterialTheme.typography.displayLarge)
        Column {
            Text(current.description, style = MaterialTheme.typography.titleMedium)
            if (today != null) {
                Text(
                    stringResource(
                        R.string.weather_high_low,
                        formatDegrees(today.max),
                        formatDegrees(today.min),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HoursCard(hours: List<HourWeather>) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            hours.forEach { hour ->
                Column(Modifier.width(58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.weather_hour, hour.hour),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Image(
                        painterResource(hour.icon.drawable),
                        null,
                        Modifier
                            .padding(vertical = 4.dp)
                            .size(28.dp),
                    )
                    Text(
                        formatDegrees(hour.temperature),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        "${hour.rainPercent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** One row per day; the bars of all days share one temperature scale. */
@Composable
private fun Days(days: List<DayWeather>) {
    if (days.isEmpty()) return
    val locale = LocalConfiguration.current.locales[0]
    val low = days.minOf { it.min }
    val span = (days.maxOf { it.max } - low).coerceAtLeast(1.0)
    days.forEachIndexed { index, day ->
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (index == 0) stringResource(R.string.weather_today)
                else LocalDate.parse(day.date).dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                Modifier.width(52.dp),
            )
            Image(painterResource(day.icon.drawable), null, Modifier.size(26.dp))
            Text(formatDegrees(day.min), Modifier.width(38.dp), textAlign = TextAlign.End)
            RangeBar(
                start = ((day.min - low) / span).toFloat(),
                end = ((day.max - low) / span).toFloat(),
                modifier = Modifier.weight(1f),
            )
            Text(formatDegrees(day.max), Modifier.width(38.dp))
        }
    }
}

/** A bar from [start] to [end], both as parts of the whole width. */
@Composable
private fun RangeBar(start: Float, end: Float, modifier: Modifier) {
    Box(
        modifier
            .height(6.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
    ) {
        Row(Modifier.fillMaxWidth()) {
            if (start > 0f) Spacer(Modifier.weight(start))
            Box(
                Modifier
                    .weight((end - start).coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            if (end < 1f) Spacer(Modifier.weight(1f - end))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ForecastScreenPreview() {
    val config = WeatherConfig(
        apiKey = "key",
        places = listOf(
            Place(1, "家", "新宿区西新宿", 0.0, 0.0),
            Place(2, "公司", "千代田区丸の内", 0.0, 0.0),
        ),
    )
    TokyoSandwichTheme(dynamicColor = false) {
        ForecastScreen(
            state = WeatherUiState(
                config,
                PlaceWeather(
                    CurrentWeather(WeatherIcon.Cloudy, "多云", 8.0, 0),
                    Forecast(
                        List(24) { HourWeather(it, WeatherIcon.Rain, 8.0, 60, 0) },
                        List(7) {
                            DayWeather("2026-12-${24 + it}", WeatherIcon.Partly, it.toDouble(), 11.0)
                        },
                        0,
                    ),
                ),
                refreshing = false,
                error = null,
            ),
            onShown = {}, onRefresh = {}, onSelect = {}, onAddPlace = {}, onSettings = {}, onBack = {},
        )
    }
}
