package com.github.aw00987.tokyosandwich.core.data.ledger

import com.github.aw00987.tokyosandwich.core.data.BackupService
import com.github.aw00987.tokyosandwich.core.data.MonthlyRecord
import com.github.aw00987.tokyosandwich.core.data.SettingsStore
import com.github.aw00987.tokyosandwich.core.data.SyncStore
import java.io.File
import java.time.YearMonth
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The totals the home tab shows follow every kind of change while they are being watched. */
class MonthTotalsFlowTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val month = YearMonth.of(2026, 10)

    @Test
    fun totalsFollowEveryChange() = runBlocking {
        val settings = SettingsStore { File(folder.root, "settings.json") }
        val ledger = LedgerRepository(FakeLedgerDao(), settings, currentMonth = { month })
        ledger.startUp()
        val backup = BackupService(ledger, SyncStore { File(folder.root, "sync.json") })

        // One collector for the whole test, like the open home tab.
        val shown = MutableStateFlow<Map<Long, Long>?>(null)
        val watching = ledger.monthTotals(month).onEach { shown.value = it.totals }.launchIn(this)
        suspend fun expect(vararg totals: Pair<Long, Long>) {
            withTimeout(5_000) { shown.first { it == totals.toMap() } }
        }
        expect()

        suspend fun add(parent: Long, kind: ItemKind, title: String): Long =
            (ledger.addItem(parent, kind, title, "") as ItemResult.Done).id

        val home = add(ROOT_ID, ItemKind.Set, "home")
        val rent = add(ROOT_ID, ItemKind.Cost, "rent")
        ledger.addBills(rent, 100, "", listOf(month))
        expect(ROOT_ID to 100, rent to 100)

        val bill = ledger.bills(rent).first().single()
        ledger.updateBill(bill.id, month, 150, "")
        expect(ROOT_ID to 150, rent to 150)

        ledger.moveItem(rent, home)
        expect(ROOT_ID to 150, home to 150, rent to 150)

        val water = ledger.items.map { all -> all.single { it.provider == ProviderKind.Water }.id }.first()
        ledger.saveProviderRecords(ProviderKind.Water, listOf(MonthlyRecord(month, 9.0, 30)))
        expect(ROOT_ID to 180, home to 150, rent to 150, water to 30)

        val export = backup.export()
        ledger.deleteBill(bill.id)
        expect(ROOT_ID to 30, water to 30)

        // An import brings the user's bills back and deletes the utilities'.
        backup.import(export)
        expect(ROOT_ID to 150, home to 150, rent to 150)
        watching.cancelAndJoin()
    }
}
