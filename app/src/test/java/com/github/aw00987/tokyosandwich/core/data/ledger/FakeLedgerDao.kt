package com.github.aw00987.tokyosandwich.core.data.ledger

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.YearMonth

/** The bill table in memory, with the rules the real one has: ids it gives out, one bill per item and month. */
class FakeLedgerDao : LedgerDao() {
    private val rows = MutableStateFlow<List<BillEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun allBills(): List<BillEntity> =
        rows.value.sortedWith(compareBy({ it.itemId }, { it.month }))

    override fun bills(itemId: Long): Flow<List<BillEntity>> =
        rows.map { all -> all.filter { it.itemId == itemId }.sortedByDescending { it.month } }

    override suspend fun billRows(itemId: Long) = rows.value.filter { it.itemId == itemId }

    override suspend fun bill(id: Long) = rows.value.firstOrNull { it.id == id }

    override suspend fun billCount(itemIds: Set<Long>) = rows.value.count { it.itemId in itemIds }

    override fun monthAmounts(month: YearMonth): Flow<List<ItemAmount>> = rows.map { all ->
        all.filter { it.month == month }.map { ItemAmount(it.itemId, it.amount) }
    }

    override fun firstMonth(): Flow<YearMonth?> = rows.map { all -> all.minOfOrNull { it.month } }

    override suspend fun insertBills(bills: List<BillEntity>): List<Long> = bills.map { bill ->
        if (rows.value.any { it.itemId == bill.itemId && it.month == bill.month }) return@map -1L
        val id = nextId++
        rows.value += bill.copy(id = id)
        id
    }

    override suspend fun updateBillRow(bill: BillEntity) = updateBillRows(listOf(bill))

    override suspend fun updateBillRows(bills: List<BillEntity>) {
        val byId = bills.associateBy { it.id }
        rows.value = rows.value.map { byId[it.id] ?: it }
    }

    override suspend fun deleteBillRow(id: Long) = delete { it.id == id }

    override suspend fun deleteBillRows(ids: Collection<Long>) = delete { it.id in ids }

    override suspend fun deleteBillsOf(itemIds: Collection<Long>) = delete { it.itemId in itemIds }

    override suspend fun deleteRecurringBillsFrom(recurringId: Long, from: YearMonth): Int {
        val before = rows.value.size
        delete { it.recurringId == recurringId && it.month >= from }
        return before - rows.value.size
    }

    override fun providerBills(itemId: Long): Flow<List<BillEntity>> = rows.map { all ->
        all.filter { it.itemId == itemId && it.origin == BillOrigin.Provider }.sortedBy { it.month }
    }

    override suspend fun deleteProviderBills(itemId: Long) =
        delete { it.itemId == itemId && it.origin == BillOrigin.Provider }

    override suspend fun deleteAllBills() = delete { true }

    private fun delete(which: (BillEntity) -> Boolean) {
        rows.value = rows.value.filterNot(which)
    }
}
