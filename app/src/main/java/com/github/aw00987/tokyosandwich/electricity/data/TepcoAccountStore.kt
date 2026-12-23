package com.github.aw00987.tokyosandwich.electricity.data

import android.content.Context
import com.github.aw00987.tokyosandwich.core.data.encryptedDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

/**
 * The user's TEPCO login as saved on the device. No password is saved: the user logs in on TEPCO's page whenever the
 * saved token has expired. The contract choice is in the settings (`SettingsStore`); the client ID (sent as
 * `x-kcx-tracking-id`/`X-API-Request-Id`) and the synced data are in the `SyncStore`, and the monthly records are bills
 * in the ledger.
 */
@Serializable
data class TepcoAccount(
    /** The access token of the last login, kept until it expires or is rejected; never renewed. */
    val accessToken: String? = null,
    /** When [accessToken] expires, in epoch milliseconds. */
    val tokenExpiresAt: Long = 0,
    /** The account's email from the last login's ID token, or null when unknown. */
    val email: String? = null,
) {
    /** The saved token, or null when there is none. */
    val token: TepcoToken? get() = accessToken?.let { TepcoToken(it, tokenExpiresAt) }
}

/** Whether a login as [new] is another account than [saved]; false when either email is unknown. */
internal fun isOtherAccount(saved: String?, new: String?): Boolean =
    saved != null && new != null && !saved.equals(new, ignoreCase = true)

/** Saves [TepcoAccount] encrypted with the Android Keystore key (`electricity_data.enc`). */
class TepcoAccountStore(context: Context) {
    private val store =
        encryptedDataStore(
            context,
            "electricity_data.enc",
            TepcoAccount.serializer(),
            TepcoAccount()
        )

    val data: Flow<TepcoAccount> = store.data

    suspend fun current(): TepcoAccount = store.data.first()

    /**
     * Saves a login: its token and, when the ID token had one, the account's email. Returns true if the email shows
     * that this is another account than the last login's, so the caller deletes that account's data.
     */
    suspend fun saveLogin(token: TepcoToken, email: String?): Boolean {
        var changed = false
        store.updateData {
            changed = isOtherAccount(it.email, email)
            it.copy(
                accessToken = token.accessToken,
                tokenExpiresAt = token.expiresAt,
                email = email ?: it.email
            )
        }
        return changed
    }

    suspend fun clearToken() {
        store.updateData { it.copy(accessToken = null, tokenExpiresAt = 0) }
    }

    /** Forgets the login and the email. */
    suspend fun clear() {
        store.updateData { TepcoAccount() }
    }
}
