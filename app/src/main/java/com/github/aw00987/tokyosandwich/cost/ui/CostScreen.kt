package com.github.aw00987.tokyosandwich.cost.ui

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.data.ledger.CostItem
import com.github.aw00987.tokyosandwich.core.data.ledger.acceptsBills
import kotlinx.coroutines.launch

/**
 * The cost tab: the user's costs as a tree, browsed like a file manager. Sets (费用集) are the folders, costs (费用) the
 * files; what an item is never changes. Every level is this same page for the item that is open: its icon and name in
 * the top bar, its note on a card, then a set's items. Long-pressing the name edits the name and icon, long-pressing
 * the note edits the note. A cost shows its recurring bills below the note (`RecurringCard.kt`), then its bills, in a
 * list of their own (`BillList.kt`), where they are added, edited and deleted. The house in the top bar puts the
 * item's card on the home tab, or takes it off.
 */
@Composable
fun CostScreen(
    viewModel: CostViewModel,
    /** Whether the item has a card on the home tab. */
    onHome: (CostItem) -> Boolean,
    /** Puts the item's card on the home tab, or takes it off. */
    onToggleHome: (CostItem) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pendingDeletion by viewModel.pendingDeletion.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val taken by viewModel.taken.collectAsStateWithLifecycle()
    val recurring by viewModel.recurring.collectAsStateWithLifecycle()
    var addingBill by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val itemActions = remember(viewModel) {
        CostItemActions(
            onOpen = viewModel::open,
            onUp = { viewModel.up() },
            onAdd = viewModel::addItem,
            onEdit = viewModel::edit,
            onSetNote = viewModel::setNote,
            onDelete = viewModel::requestDeletion,
            onMove = viewModel::move,
            onReorder = viewModel::reorder,
            nameClash = viewModel::nameClash,
        )
    }
    val billActions = remember(viewModel) {
        CostBillActions(
            onAdd = { addingBill = true },
            onUpdate = viewModel::updateBill,
            onDelete = viewModel::deleteBill,
            onAddRecurring = viewModel::addRecurring,
            onChangeRecurring = viewModel::changeRecurringAmount,
            onStopRecurring = viewModel::stopRecurring,
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event -> snackbar.tell(event, resources, viewModel::undoMove) }
    }

    val shown = state ?: return
    BackHandler(enabled = addingBill || shown.parent != null) {
        if (addingBill) addingBill = false else viewModel.up()
    }

    pendingDeletion?.let { pending ->
        DeletionDialog(
            pending,
            viewModel::confirmDeletion,
            viewModel::cancelDeletion
        )
    }

    if (addingBill && shown.current.acceptsBills) {
        AddBillScreen(
            target = shown.path.joinToString(" › ") { itemTitle(resources, it) },
            taken = taken,
            onBack = { addingBill = false },
            onSave = {
                viewModel.addBill(it)
                addingBill = false
            },
        )
    } else {
        CostLevel(
            state = shown,
            bills = CostBills(bills, recurring, taken),
            itemActions = itemActions,
            billActions = billActions,
            snackbar = snackbar,
            onHome = onHome(shown.current),
            onToggleHome = {
                val added = !onHome(shown.current)
                onToggleHome(shown.current)
                scope.launch {
                    snackbar.showSnackbar(
                        resources.getString(if (added) R.string.home_added else R.string.home_removed),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }
}

/** Tells the user once what happened; a move can be undone from there. */
private suspend fun SnackbarHostState.tell(
    event: CostEvent,
    resources: Resources,
    onUndoMove: (CostEvent.Moved) -> Unit,
) {
    when (event) {
        is CostEvent.Moved -> {
            val result = showSnackbar(
                message = resources.getString(
                    R.string.cost_moved,
                    itemTitle(resources, event.target)
                ),
                actionLabel = resources.getString(R.string.cost_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onUndoMove(event)
        }

        is CostEvent.NameTaken -> showSnackbar(
            resources.getString(
                R.string.cost_name_clash,
                itemTitle(resources, event.level),
                itemTitle(resources, event.clash),
            )
        )

        is CostEvent.BillsAdded -> showSnackbar(
            resources.getString(R.string.bill_added, event.count)
        )

        is CostEvent.RecurringAdded -> showSnackbar(
            if (event.count > 0) resources.getString(R.string.bill_added, event.count)
            else resources.getString(R.string.bill_saved_recurring)
        )

        is CostEvent.RecurringChanged -> showSnackbar(
            resources.getString(
                R.string.recurring_changed,
                monthText(resources, event.from)
            )
        )

        is CostEvent.RecurringStopped -> showSnackbar(
            resources.getString(
                R.string.recurring_stopped,
                monthText(resources, event.from)
            )
        )

        is CostEvent.BillsDeleted -> showSnackbar(
            resources.getString(R.string.bill_deleted, event.count)
        )

        is CostEvent.BillConflict -> showSnackbar(
            resources.getString(R.string.bill_conflict, monthsText(resources, event.months))
        )
    }
}
