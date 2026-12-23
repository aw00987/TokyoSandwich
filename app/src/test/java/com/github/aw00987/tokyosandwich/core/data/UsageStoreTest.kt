package com.github.aw00987.tokyosandwich.core.data

import com.github.aw00987.tokyosandwich.core.data.ledger.FakeLedgerDao
import com.github.aw00987.tokyosandwich.core.data.ledger.LedgerRepository
import com.github.aw00987.tokyosandwich.core.data.ledger.ProviderKind
import java.io.File
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Which saved months a sync keeps. Uses real settings files and the bill table in memory. */
class UsageStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var stores: Map<ProviderKind, UsageStore>

    @Before
    fun open() = runBlocking {
        val settings = SettingsStore { File(folder.root, "settings.json") }
        val sync = SyncStore { File(folder.root, "sync.json") }
        val ledger = LedgerRepository(FakeLedgerDao(), settings)
        ledger.startUp()
        stores = ProviderKind.entries.associateWith { UsageStore(settings, sync, ledger, it) }
    }

    private fun usage(contract: String, vararg months: Int, cost: Long = 1_000) = UsageData(
        contract = ContractInfo(contract, "No. $contract"),
        records = months.map { MonthlyRecord(YearMonth.of(2026, it), 10.0, cost) },
    )

    private suspend fun UsageStore.months() =
        data.first().data?.records?.map { it.month.monthValue to it.cost }

    @Test
    fun aSyncOfTheSameContractKeepsTheMonthsItDidNotReturn() = runBlocking {
        val store = stores.getValue(ProviderKind.Electricity)
        store.save(usage("A", 1, 2), syncedAt = 1)
        store.save(usage("A", 2, 3, cost = 2_000), syncedAt = 2)
        assertEquals(listOf(1 to 1_000L, 2 to 2_000L, 3 to 2_000L), store.months())
    }

    @Test
    fun aSyncOfAnotherContractReplacesEveryMonth() = runBlocking {
        for ((kind, store) in stores) {
            store.save(usage("A", 1, 2), syncedAt = 1)
            store.save(usage("B", 2, 3, cost = 2_000), syncedAt = 2)
            assertEquals("$kind", listOf(2 to 2_000L, 3 to 2_000L), store.months())
            assertEquals("B", store.data.first().data!!.contract.id)
        }
    }

    @Test
    fun oneProvidersContractChangeLeavesTheOthersAlone() = runBlocking {
        val water = stores.getValue(ProviderKind.Water)
        val gas = stores.getValue(ProviderKind.Gas)
        water.save(usage("A", 1), syncedAt = 1)
        gas.save(usage("A", 1), syncedAt = 1)
        gas.save(usage("B", 2), syncedAt = 2)
        assertEquals(listOf(1 to 1_000L), water.months())
    }

    @Test
    fun forgettingTheAccountDeletesItsDataAndContractChoice() = runBlocking {
        val store = stores.getValue(ProviderKind.Electricity)
        store.selectContract("A")
        store.save(usage("A", 1), syncedAt = 1)
        store.forgetAccount()
        assertNull(store.months())
        assertNull(store.selectedContract())
        store.save(usage("A", 2), syncedAt = 2)
        assertEquals(listOf(2 to 1_000L), store.months())
    }
}
