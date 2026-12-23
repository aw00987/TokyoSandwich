package com.github.aw00987.tokyosandwich.core.data.ledger

import com.github.aw00987.tokyosandwich.core.data.BackupService
import com.github.aw00987.tokyosandwich.core.data.MonthlyRecord
import com.github.aw00987.tokyosandwich.core.data.SettingsStore
import com.github.aw00987.tokyosandwich.core.data.SyncStore
import java.io.File
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What happens to the bills when `settings.json`, which holds the cost tree, cannot be read. Uses real files. */
class LostSettingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dao = FakeLedgerDao()
    private val now = YearMonth.of(2026, 12)
    private var starts = 0

    /** The app as it starts: a DataStore may be opened only once per file, so each start works on a copy. */
    private fun start(settings: String?): Pair<LedgerRepository, File> = runBlocking {
        val run = folder.newFolder("run${++starts}")
        val file = File(run, "settings.json")
        settings?.let(file::writeText)
        val ledger = LedgerRepository(dao, SettingsStore { file }, currentMonth = { now })
        ledger.startUp()
        ledger to file
    }

    private fun File.damagedCopies() = parentFile!!.listFiles()!!.filter { ".damaged-" in it.name }

    private suspend fun LedgerRepository.itemNamed(title: String) = items.first().single { it.title == title }

    /** A cost with a manual and a recurring bill, and a synced one; returns the settings file as saved. */
    private fun filled(): String = runBlocking {
        val (ledger, file) = start(null)
        ledger.addItem(ROOT_ID, ItemKind.Cost, "rent", "")
        val rent = ledger.itemNamed("rent").id
        ledger.addBills(rent, 80_000, "", listOf(YearMonth.of(2026, 1)))
        ledger.addRecurring(rent, 90_000, "", YearMonth.of(2026, 11), null)
        ledger.saveProviderRecords(
            ProviderKind.Water, listOf(MonthlyRecord(YearMonth.of(2026, 10), 9.0, 3_000))
        )
        file.readText()
    }

    @Test
    fun damagedSettingsKeepTheFileAndEveryBill() = runBlocking {
        val saved = filled()
        val bills = dao.allBills()
        assertEquals(4, bills.size)
        for (broken in listOf(saved.dropLast(20), "", "not json")) {
            val (ledger, file) = start(broken)
            assertEquals(broken, file.damagedCopies().single().readText())
            assertEquals(bills, dao.allBills())
            // The utilities' items have the same ids in every tree, so their records are still shown.
            assertEquals(1, ledger.providerRecords(ProviderKind.Water).first().size)
            // The next start reads the new settings, and still deletes nothing.
            val (_, next) = start(file.readText())
            assertTrue(next.damagedCopies().isEmpty())
            assertEquals(bills, dao.allBills())
        }
    }

    @Test
    fun newItemsDoNotTakeOverTheBillsOfTheLostTree() = runBlocking {
        filled()
        val (ledger, _) = start("not json")
        ledger.addItem(ROOT_ID, ItemKind.Cost, "food", "")
        assertTrue(ledger.bills(ledger.itemNamed("food").id).first().isEmpty())
    }

    @Test
    fun anExportLeavesTheLostBillsOutAndCanBeImported() = runBlocking {
        filled()
        val (ledger, file) = start("not json")
        val backup = BackupService(ledger, SyncStore { File(file.parentFile, "sync.json") })
        ledger.addItem(ROOT_ID, ItemKind.Cost, "food", "")
        ledger.addBills(ledger.itemNamed("food").id, 500, "", listOf(YearMonth.of(2026, 2)))
        backup.import(backup.export())
        assertEquals(listOf(500L), dao.allBills().map { it.amount })
        assertFalse(file.readText().contains("\"keepsLostBills\":true"))
    }

    @Test
    fun billsThatDoNotFitAReadableTreeAreStillDeleted() = runBlocking {
        val saved = filled()
        val stray = BillEntity(
            itemId = 99, month = now, amount = 1, origin = BillOrigin.Manual, createdAt = 0
        )
        dao.insertBills(listOf(stray))
        start(saved)
        assertEquals(4, dao.allBills().size)
        assertTrue(dao.allBills().none { it.itemId == 99L })
    }

    @Test
    fun aNewInstallationStartsWithTheDefaultTree() = runBlocking {
        val (ledger, file) = start(null)
        assertEquals(defaultTree().items, ledger.items.first())
        assertTrue(file.damagedCopies().isEmpty())
        assertFalse(file.readText().contains("\"keepsLostBills\":true"))
    }
}
