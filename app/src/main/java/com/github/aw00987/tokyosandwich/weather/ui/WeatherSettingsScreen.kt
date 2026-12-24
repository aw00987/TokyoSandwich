package com.github.aw00987.tokyosandwich.weather.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.ui.SectionTitle
import com.github.aw00987.tokyosandwich.weather.data.FoundPlace
import com.github.aw00987.tokyosandwich.weather.data.WeatherConfig

/** The places (the selected one is the widget's) and the Google API key. The saved key is not shown again. */
@Composable
fun WeatherSettingsScreen(
    config: WeatherConfig,
    onSelect: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onAddPlace: () -> Unit,
    onSaveKey: (String) -> Unit,
    onBack: () -> Unit,
) {
    WeatherPageLayout(stringResource(R.string.weather_settings), onBack) {
        SectionTitle(stringResource(R.string.weather_places))
        Text(
            stringResource(
                if (config.places.isEmpty()) R.string.weather_no_place
                else R.string.weather_default_place
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        config.places.forEach { place ->
            val selected = place.id == config.selected?.id
            ListItem(
                headlineContent = { Text(place.name) },
                supportingContent = { Text(place.address) },
                leadingContent = { RadioButton(selected = selected, onClick = null) },
                trailingContent = {
                    IconButton(onClick = { onRemove(place.id) }) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            stringResource(R.string.weather_remove_place, place.name),
                        )
                    }
                },
                modifier = Modifier.selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = { onSelect(place.id) },
                ),
            )
        }
        Button(onClick = onAddPlace, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.weather_add_place))
        }

        HorizontalDivider(Modifier.padding(vertical = 20.dp))
        SectionTitle(stringResource(R.string.weather_api_key))
        if (config.apiKey != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.weather_key_saved), Modifier.weight(1f))
                OutlinedButton(onClick = { onSaveKey("") }) {
                    Text(stringResource(R.string.weather_key_delete))
                }
            }
        } else {
            var key by rememberSaveable { mutableStateOf("") }
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (key.isNotBlank()) onSaveKey(key) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
            Button(onClick = { onSaveKey(key) }, enabled = key.isNotBlank()) {
                Text(stringResource(R.string.weather_key_save))
            }
        }
    }
}

/** Name a place, search for its address or station, and tap a result to save it. */
@Composable
fun AddPlaceScreen(
    taken: List<String>,
    found: SearchState,
    onSearch: (String) -> Unit,
    onAdd: (name: String, place: FoundPlace) -> Unit,
    onBack: () -> Unit,
) {
    val home = stringResource(R.string.weather_place_name_home)
    val office = stringResource(R.string.weather_place_name_office)
    var name by rememberSaveable {
        mutableStateOf(listOf(home, office).firstOrNull { it !in taken }.orEmpty())
    }
    WeatherPageLayout(stringResource(R.string.weather_add_place), onBack) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.weather_place_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        PlaceSearchField(onSearch)
        when (found) {
            SearchState.Idle, SearchState.Running -> Unit
            SearchState.Failed -> Text(
                stringResource(R.string.weather_search_failed),
                color = MaterialTheme.colorScheme.error,
            )

            is SearchState.Found -> {
                if (found.places.isEmpty()) Text(stringResource(R.string.weather_search_none))
                found.places.forEach { place ->
                    ListItem(
                        headlineContent = { Text(place.address) },
                        leadingContent = { Icon(painterResource(R.drawable.ic_place), null) },
                        modifier = Modifier.selectable(
                            selected = false,
                            enabled = name.isNotBlank(),
                            role = Role.Button,
                            onClick = { onAdd(name.trim(), place) },
                        ),
                    )
                }
            }
        }
    }
}
