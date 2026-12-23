package com.github.aw00987.tokyosandwich.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.data.SyncError
import com.github.aw00987.tokyosandwich.core.data.ledger.ProviderKind
import com.github.aw00987.tokyosandwich.core.data.needsLogin
import com.github.aw00987.tokyosandwich.core.ui.ErrorText
import com.github.aw00987.tokyosandwich.core.ui.ProviderStyle
import com.github.aw00987.tokyosandwich.core.ui.ProviderUiState
import com.github.aw00987.tokyosandwich.core.ui.ProviderViewModel
import com.github.aw00987.tokyosandwich.core.ui.SyncErrorDialog
import com.github.aw00987.tokyosandwich.electricity.ui.ElectricityViewModel
import com.github.aw00987.tokyosandwich.electricity.ui.electricityErrorText
import com.github.aw00987.tokyosandwich.electricity.ui.electricityStyle
import com.github.aw00987.tokyosandwich.gas.ui.GasViewModel
import com.github.aw00987.tokyosandwich.gas.ui.gasErrorText
import com.github.aw00987.tokyosandwich.gas.ui.gasStyle
import com.github.aw00987.tokyosandwich.water.ui.WaterViewModel
import com.github.aw00987.tokyosandwich.water.ui.waterErrorText
import com.github.aw00987.tokyosandwich.water.ui.waterStyle

/** What the home tab, the settings tab and the error dialog need of one provider; the same for every provider. */
class ProviderEntry(
    val key: String,
    val viewModel: ProviderViewModel,
    val state: ProviderUiState,
    val error: SyncError?,
    val style: ProviderStyle,
    /** The account in the settings row, or "not logged in"; none while loading. */
    val status: String?,
    /** The provider's settings page, where the user logs in. */
    val loginPage: SettingsPage,
    val errorText: @Composable (SyncError) -> ErrorText,
)

/** Every provider's [ProviderEntry]. */
class ProviderEntries(
    private val water: ProviderEntry,
    private val electricity: ProviderEntry,
    private val gas: ProviderEntry,
) {
    operator fun get(kind: ProviderKind): ProviderEntry = when (kind) {
        ProviderKind.Water -> water
        ProviderKind.Electricity -> electricity
        ProviderKind.Gas -> gas
    }

    /** In the order of the settings page's rows. */
    val inSettings: List<ProviderEntry> = listOf(electricity, gas, water)

    /** The first provider whose last sync failed, or null. */
    val failed: ProviderEntry? = listOf(water, electricity, gas).firstOrNull { it.error != null }
}

/** The providers' entries as of now, from their view models. */
@Composable
fun providerEntries(
    water: WaterViewModel,
    electricity: ElectricityViewModel,
    gas: GasViewModel,
): ProviderEntries {
    val waterLoginId by water.loginId.collectAsStateWithLifecycle()
    val gasLoginId by gas.loginId.collectAsStateWithLifecycle()
    return ProviderEntries(
        water = providerEntry(
            "water", water, waterStyle(), accountStatus(waterLoginId), SettingsPage.TokyoWater,
        ) { waterErrorText(it) },
        electricity = providerEntry(
            "electricity", electricity, electricityStyle(), tepcoStatus(electricity),
            SettingsPage.Tepco,
        ) { electricityErrorText(it) },
        gas = providerEntry(
            "gas", gas, gasStyle(), accountStatus(gasLoginId), SettingsPage.TokyoGas,
        ) { gasErrorText(it) },
    )
}

@Composable
private fun providerEntry(
    key: String,
    viewModel: ProviderViewModel,
    style: ProviderStyle,
    status: String?,
    loginPage: SettingsPage,
    errorText: @Composable (SyncError) -> ErrorText,
): ProviderEntry {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error by viewModel.syncError.collectAsStateWithLifecycle()
    return ProviderEntry(key, viewModel, state, error, style, status, loginPage, errorText)
}

/** TEPCO's status line: with data but no known email there is a login, but no account to show. */
@Composable
private fun tepcoStatus(electricity: ElectricityViewModel): String? {
    val email by electricity.email.collectAsStateWithLifecycle()
    val state by electricity.state.collectAsStateWithLifecycle()
    return if (email.isNullOrEmpty() && state is ProviderUiState.Content) null
    else accountStatus(email)
}

/** A provider's status line in the settings: its account, or "not logged in"; none while loading (null). */
@Composable
private fun accountStatus(account: String?): String? = when {
    account == null -> null
    account.isEmpty() -> stringResource(R.string.not_logged_in)
    else -> account
}

/**
 * The dialog of a failed sync, one at a time: the next provider's error shows after this one is dismissed. A failure
 * that needs a new login first opens that provider's settings page ([onOpenSettings]), so the dialog is shown where
 * the user logs in.
 */
@Composable
fun SyncErrors(entries: ProviderEntries, onOpenSettings: (SettingsPage) -> Unit) {
    val failed = entries.failed
    LaunchedEffect(failed?.key, failed?.error) {
        if (failed != null && failed.error?.needsLogin == true) onOpenSettings(failed.loginPage)
    }
    failed?.let { entry ->
        entry.error?.let { SyncErrorDialog(entry.errorText(it), entry.viewModel::dismissError) }
    }
}
