package com.github.aw00987.tokyosandwich.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.data.BackupProblem
import com.github.aw00987.tokyosandwich.core.ui.ProviderSettingsItem
import com.github.aw00987.tokyosandwich.core.ui.ProviderUiState
import com.github.aw00987.tokyosandwich.electricity.ui.ElectricityViewModel
import com.github.aw00987.tokyosandwich.electricity.ui.TepcoLoginScreen
import com.github.aw00987.tokyosandwich.electricity.ui.TepcoSettingsScreen
import com.github.aw00987.tokyosandwich.gas.ui.GasViewModel
import com.github.aw00987.tokyosandwich.gas.ui.TokyoGasSettingsScreen
import com.github.aw00987.tokyosandwich.water.ui.TokyoWaterSettingsScreen
import com.github.aw00987.tokyosandwich.water.ui.WaterViewModel
import com.github.aw00987.tokyosandwich.weather.ui.WeatherPage
import com.github.aw00987.tokyosandwich.weather.ui.WeatherPages
import com.github.aw00987.tokyosandwich.weather.ui.WeatherViewModel

/**
 * The settings tab: its first level ([SettingsScreen]) or the provider's page that is open ([page]). [onLoggedIn] is
 * called when a login has started its sync.
 */
@Composable
fun SettingsTab(
    page: SettingsPage,
    onOpenPage: (SettingsPage) -> Unit,
    onLoggedIn: () -> Unit,
    entries: ProviderEntries,
    water: WaterViewModel,
    electricity: ElectricityViewModel,
    gas: GasViewModel,
    backup: BackupViewModel,
    weather: WeatherViewModel,
    snackbar: SnackbarHostState,
) {
    val toRoot = { onOpenPage(SettingsPage.Root) }
    // System back leaves a sub-page before it leaves the app (the login page handles back itself).
    BackHandler(
        enabled = page in setOf(
            SettingsPage.TokyoWater,
            SettingsPage.Tepco,
            SettingsPage.TokyoGas,
        ),
        onBack = toRoot,
    )
    when (page) {
        SettingsPage.Root -> {
            val backupRunning by backup.running.collectAsStateWithLifecycle()
            SettingsScreen(
                providers = {
                    entries.inSettings.forEach { entry ->
                        ProviderSettingsItem(
                            icon = entry.style.icon,
                            name = entry.style.name,
                            status = entry.status,
                            state = entry.state,
                            onOpen = { onOpenPage(entry.loginPage) },
                            onRefresh = entry.viewModel::refresh,
                        )
                    }
                },
                onOpenWeather = { onOpenPage(SettingsPage.Weather) },
                backupRunning = backupRunning,
                snackbar = snackbar,
                onExport = backup::export,
                onImport = backup::import,
            )
        }

        SettingsPage.TokyoWater -> WaterPage(water, onBack = toRoot, onLoggedIn)

        SettingsPage.Tepco -> TepcoPage(
            electricity,
            onBack = toRoot,
            onLogin = { onOpenPage(SettingsPage.TepcoLogin) },
        )

        SettingsPage.TepcoLogin -> TepcoLoginScreen(
            onCode = { code, verifier ->
                electricity.login(code, verifier)
                toRoot()
                onLoggedIn()
            },
            onError = { code ->
                electricity.loginFailed(code)
                onOpenPage(SettingsPage.Tepco)
            },
            onBack = { onOpenPage(SettingsPage.Tepco) },
        )

        SettingsPage.TokyoGas -> GasPage(gas, onBack = toRoot, onLoggedIn)

        // Handles back itself, like the login page.
        SettingsPage.Weather -> WeatherPages(weather, WeatherPage.Settings, onBack = toRoot)
    }
}

@Composable
private fun WaterPage(water: WaterViewModel, onBack: () -> Unit, onLoggedIn: () -> Unit) {
    val loginId by water.loginId.collectAsStateWithLifecycle()
    val contracts by water.contracts.collectAsStateWithLifecycle()
    TokyoWaterSettingsScreen(
        savedLoginId = loginId,
        contracts = contracts,
        onBack = onBack,
        onLogin = { id, password ->
            if (id == null) water.refresh() else water.login(id, password)
            onLoggedIn()
        },
        onLogout = water::logout,
        onSelectContract = water::selectContract,
    )
}

@Composable
private fun TepcoPage(
    electricity: ElectricityViewModel,
    onBack: () -> Unit,
    onLogin: () -> Unit,
) {
    val state by electricity.state.collectAsStateWithLifecycle()
    val email by electricity.email.collectAsStateWithLifecycle()
    val contracts by electricity.contracts.collectAsStateWithLifecycle()
    TepcoSettingsScreen(
        email = email.orEmpty(),
        loggedIn = state is ProviderUiState.Content || !email.isNullOrEmpty() || contracts != null,
        contracts = contracts,
        onBack = onBack,
        onLogin = onLogin,
        onLogout = electricity::logout,
        onSelectContract = electricity::selectContract,
    )
}

@Composable
private fun GasPage(gas: GasViewModel, onBack: () -> Unit, onLoggedIn: () -> Unit) {
    val loginId by gas.loginId.collectAsStateWithLifecycle()
    val contracts by gas.contracts.collectAsStateWithLifecycle()
    TokyoGasSettingsScreen(
        savedLoginId = loginId,
        contracts = contracts,
        onBack = onBack,
        onLogin = { id, password ->
            if (id == null) gas.refresh() else gas.login(id, password)
            onLoggedIn()
        },
        onLogout = gas::logout,
        onSelectContract = gas::selectContract,
    )
}

/**
 * The settings tab's snackbar, with the results of exports and imports. Call it outside the tab, so a result that
 * comes after the tab was left is still shown there.
 */
@Composable
fun rememberBackupSnackbar(backup: BackupViewModel): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(backup) {
        backup.events.collect { event ->
            snackbar.showSnackbar(resources.getString(backupMessage(event)))
        }
    }
    return snackbar
}

/** The snackbar text of an export's or import's result. */
private fun backupMessage(event: BackupEvent): Int = when (event) {
    BackupEvent.Exported -> R.string.backup_exported
    BackupEvent.Imported -> R.string.backup_imported
    is BackupEvent.Failed -> when (event.problem) {
        null -> R.string.backup_failed_io
        BackupProblem.NotABackup -> R.string.backup_failed_not_backup
        BackupProblem.OtherVersion -> R.string.backup_failed_version
        BackupProblem.BrokenTree -> R.string.backup_failed_tree
        BackupProblem.BrokenBills -> R.string.backup_failed_bills
        BackupProblem.DuplicateMonth -> R.string.backup_failed_duplicate
    }
}
