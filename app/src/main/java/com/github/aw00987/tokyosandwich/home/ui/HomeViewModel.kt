package com.github.aw00987.tokyosandwich.home.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.aw00987.tokyosandwich.core.data.HomeCard
import com.github.aw00987.tokyosandwich.core.data.HomeLayout
import com.github.aw00987.tokyosandwich.core.data.SettingsStore
import com.github.aw00987.tokyosandwich.core.data.homeCardOf
import com.github.aw00987.tokyosandwich.core.data.ledger.BillEntity
import com.github.aw00987.tokyosandwich.core.data.ledger.CostItem
import com.github.aw00987.tokyosandwich.core.data.ledger.LedgerRepository
import com.github.aw00987.tokyosandwich.core.data.ledger.MonthRange
import com.github.aw00987.tokyosandwich.core.data.ledger.MonthTotals
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the home tab shows. */
data class HomeUiState(
    /** The month every card shows. */
    val month: YearMonth,
    /** The months that can be picked: from the first one with a bill to the last complete one. */
    val range: MonthRange,
    /** The cards, top to bottom. */
    val cards: List<HomeCard>,
    /** The cost tree, for the cards that show an item. */
    val items: List<CostItem>,
    /** What every item cost in [month]; null while it is being computed. */
    val totals: MonthTotals?,
)

/** The months the home tab offers: [first] (the earliest bill) through [last], or [last] alone. */
fun homeMonths(first: YearMonth?, last: YearMonth): MonthRange =
    MonthRange(if (first != null && first < last) first else last, last)

/**
 * The home tab: the month picked at its top (the last complete month until the user picks another), its cards (the
 * layout saved in the settings) and the month's totals of the cost tree, which follow every change to the bills and
 * the tree.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val ledger: LedgerRepository,
    private val settings: SettingsStore,
    private val saved: SavedStateHandle,
    currentMonth: () -> YearMonth = YearMonth::now,
) : ViewModel() {
    private val lastMonth = currentMonth().minusMonths(1)

    private val range: Flow<MonthRange> = ledger.firstMonth.map { homeMonths(it, lastMonth) }

    // Kept as text, which a saved state always takes.
    private val picked: Flow<YearMonth?> =
        saved.getStateFlow<String?>(KEY_MONTH, null).map { it?.let(YearMonth::parse) }

    private val month: Flow<YearMonth> = combine(picked, range) { month, range ->
        (month ?: lastMonth).coerceIn(range.start, range.end)
    }.distinctUntilChanged()

    // Starts with null, so the rest of the state does not wait for the first totals.
    private val monthTotals: Flow<MonthTotals?> =
        month.flatMapLatest<YearMonth, MonthTotals?> { ledger.monthTotals(it) }
            .onStart { emit(null) }

    private val layout: Flow<HomeLayout> = settings.data.map { it.home }.distinctUntilChanged()

    /** Null until the settings are read. */
    val state: StateFlow<HomeUiState?> =
        combine(
            month,
            range,
            layout,
            ledger.items,
            monthTotals
        ) { month, range, layout, items, totals ->
            // The totals of the month shown before are not this month's.
            HomeUiState(month, range, layout.cards, items, totals?.takeIf { it.month == month })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectMonth(month: YearMonth) {
        saved[KEY_MONTH] = month.toString()
    }

    /** The bills of a cost, newest first, for its card's chart. */
    fun bills(itemId: Long): Flow<List<BillEntity>> = ledger.bills(itemId)

    /** Puts the item's card at the bottom of the home tab, or takes it away when it is there. */
    fun toggle(item: CostItem) = change { layout ->
        val card = homeCardOf(item)
        if (card in layout) layout.minus(card) else layout.plus(card)
    }

    fun remove(card: HomeCard) = change { it.minus(card) }

    /** Puts a removed card back at [index] (undo). */
    fun restore(card: HomeCard, index: Int) = change { it.plus(card, index) }

    /** Moves the card [key] to position [to]. */
    fun move(key: String, to: Int) = change { it.moved(key, to) }

    private fun change(transform: (HomeLayout) -> HomeLayout) {
        viewModelScope.launch { settings.update { it.copy(home = transform(it.home)) } }
    }

    private companion object {
        const val KEY_MONTH = "home_month"
    }
}
