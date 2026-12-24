package com.github.aw00987.tokyosandwich.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.calendar.ui.CalendarScreen
import com.github.aw00987.tokyosandwich.core.data.homeCardOf
import com.github.aw00987.tokyosandwich.core.ui.ProviderHomeSection
import com.github.aw00987.tokyosandwich.cost.ui.CostScreen
import com.github.aw00987.tokyosandwich.cost.ui.CostViewModel
import com.github.aw00987.tokyosandwich.electricity.ui.ElectricityViewModel
import com.github.aw00987.tokyosandwich.gas.ui.GasViewModel
import com.github.aw00987.tokyosandwich.home.ui.HomeScreen
import com.github.aw00987.tokyosandwich.home.ui.HomeViewModel
import com.github.aw00987.tokyosandwich.water.ui.WaterViewModel
import com.github.aw00987.tokyosandwich.weather.ui.WeatherPage
import com.github.aw00987.tokyosandwich.weather.ui.WeatherPages
import com.github.aw00987.tokyosandwich.weather.ui.WeatherViewModel

private enum class Tab(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int
) {
    Cost(R.string.tab_cost, R.drawable.ic_cost, R.drawable.ic_cost_filled),
    Home(R.string.tab_home, R.drawable.ic_home, R.drawable.ic_home_filled),
    Settings(R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
}

/** The pages the home screen widget opens: its time side the calendar, its weather side the forecast. */
enum class WidgetPage { Calendar, Weather }

/**
 * Root composable: bottom navigation between the cost tab (the cost tree), the home tab (the cards the user put
 * there, `home/ui/HomeScreen`) and the settings tab ([SettingsTab]), and the dialogs of failed syncs, which can come up
 * on any tab ([SyncErrors]). What a tab shows of the providers comes from their [ProviderEntries].
 *
 * A [widgetPage] takes the place of all that until the user goes back ([onLeaveWidgetPage]).
 */
@Composable
fun AppRoot(
    water: WaterViewModel,
    electricity: ElectricityViewModel,
    gas: GasViewModel,
    cost: CostViewModel,
    home: HomeViewModel,
    backup: BackupViewModel,
    weather: WeatherViewModel,
    widgetPage: WidgetPage?,
    onShowTabs: () -> Unit,
    onLeaveWidgetPage: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.Root) }
    val homeState by home.state.collectAsStateWithLifecycle()
    val providers = providerEntries(water, electricity, gas)
    val settingsSnackbar = rememberBackupSnackbar(backup)

    SyncErrors(
        providers,
        onOpenSettings = { page ->
            settingsPage = page
            tab = Tab.Settings
            onShowTabs()
        },
    )

    when (widgetPage) {
        WidgetPage.Calendar -> return CalendarScreen(onBack = onLeaveWidgetPage)
        WidgetPage.Weather ->
            return WeatherPages(weather, WeatherPage.Forecast, onBack = onLeaveWidgetPage)

        null -> Unit
    }

    Scaffold(
        // Each tab draws its own top app bar, so only the bottom bar's space is reserved here.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    val selected = item == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = item },
                        icon = {
                            Icon(
                                painterResource(if (selected) item.selectedIcon else item.icon),
                                null
                            )
                        },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            when (tab) {
                Tab.Cost -> CostScreen(
                    cost,
                    onHome = { item -> homeState?.cards?.any { it.key == homeCardOf(item).key } == true },
                    onToggleHome = home::toggle,
                )

                Tab.Home -> HomeScreen(
                    state = homeState,
                    onSelectMonth = home::selectMonth,
                    onMove = home::move,
                    onRemove = home::remove,
                    onRestore = home::restore,
                    bills = home::bills,
                ) { kind, month, cardModifier ->
                    val entry = providers[kind]
                    ProviderHomeSection(
                        entry.state, entry.style, month, entry.viewModel::refresh, cardModifier,
                    )
                }

                Tab.Settings -> SettingsTab(
                    page = settingsPage,
                    onOpenPage = { settingsPage = it },
                    onLoggedIn = { tab = Tab.Home },
                    entries = providers,
                    water = water,
                    electricity = electricity,
                    gas = gas,
                    backup = backup,
                    weather = weather,
                    snackbar = settingsSnackbar,
                )
            }
        }
    }
}
