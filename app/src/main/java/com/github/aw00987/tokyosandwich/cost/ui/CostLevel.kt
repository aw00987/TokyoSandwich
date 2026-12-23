package com.github.aw00987.tokyosandwich.cost.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.data.ledger.BillEntity
import com.github.aw00987.tokyosandwich.core.data.ledger.CostItem
import com.github.aw00987.tokyosandwich.core.data.ledger.ItemKind
import com.github.aw00987.tokyosandwich.core.data.ledger.RecurringBill
import com.github.aw00987.tokyosandwich.core.data.ledger.TakenMonths
import com.github.aw00987.tokyosandwich.core.data.ledger.acceptsBills
import com.github.aw00987.tokyosandwich.core.data.ledger.acceptsChildren
import com.github.aw00987.tokyosandwich.core.data.ledger.deletable
import java.time.YearMonth

/** The open cost's bills and what they take; empty on a set. */
@Immutable
data class CostBills(
    val bills: List<BillEntity>,
    val recurring: List<RecurringBill>,
    val taken: TakenMonths,
)

/** What the user can do with the items of a level. */
class CostItemActions(
    val onOpen: (id: Long) -> Unit,
    val onUp: () -> Unit,
    val onAdd: (kind: ItemKind, title: String, note: String, icon: String?) -> Unit,
    val onEdit: (id: Long, title: String?, icon: String?) -> Unit,
    val onSetNote: (id: Long, note: String) -> Unit,
    /** Asks to delete the open item. */
    val onDelete: () -> Unit,
    val onMove: (id: Long, targetId: Long) -> Unit,
    val onReorder: (id: Long, beforeId: Long?) -> Unit,
    /** The item of level parentId whose name clashes with title (null: the item's own), leaving out item itself. */
    val nameClash: (parentId: Long, title: String?, item: CostItem?) -> CostItem?,
)

/** What the user can do with the open cost's bills. */
class CostBillActions(
    val onAdd: () -> Unit,
    val onUpdate: (bill: BillEntity, month: YearMonth, amount: Long, note: String) -> Unit,
    val onDelete: (BillEntity) -> Unit,
    val onAddRecurring: (amount: Long, note: String, start: YearMonth, end: YearMonth?) -> Unit,
    val onChangeRecurring: (RecurringBill, from: YearMonth, amount: Long) -> Unit,
    val onStopRecurring: (RecurringBill, from: YearMonth) -> Unit,
)

/**
 * One level of the tree: the open item's top bar, the way to it, its note, and then a cost's bills or a set's items.
 * [onHome] is whether the item has a card on the home tab.
 */
@Composable
internal fun CostLevel(
    state: CostUiState,
    bills: CostBills,
    itemActions: CostItemActions,
    billActions: CostBillActions,
    snackbar: SnackbarHostState,
    onHome: Boolean,
    onToggleHome: () -> Unit,
) {
    val current = state.current
    // The kind of the item being created, while its dialog is open.
    var creating by rememberSaveable { mutableStateOf<ItemKind?>(null) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    if (renaming) {
        ItemEditDialog(
            item = current,
            clash = { title ->
                current.parentId?.let { itemActions.nameClash(it, title, current) }
            },
            onDismiss = { renaming = false },
            onSave = { title, icon ->
                itemActions.onEdit(current.id, title, icon)
                renaming = false
            },
        )
    }
    if (editingNote) {
        TextEditDialog(
            heading = stringResource(R.string.cost_edit_note),
            initial = current.note,
            singleLine = false,
            onDismiss = { editingNote = false },
            onSave = {
                itemActions.onSetNote(current.id, it)
                editingNote = false
            },
        )
    }
    creating?.let { kind ->
        NewItemDialog(
            kind = kind,
            clash = { title -> itemActions.nameClash(current.id, title, null) },
            onDismiss = { creating = null },
            onSave = { title, note, icon ->
                itemActions.onAdd(kind, title, note, icon)
                creating = null
            },
        )
    }

    Scaffold(
        topBar = {
            CostTopBar(
                current = current,
                isRoot = state.parent == null,
                onHome = onHome,
                onToggleHome = onToggleHome,
                onUp = itemActions.onUp,
                onRename = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    renaming = true
                },
                onCreate = { creating = it },
                onDelete = itemActions.onDelete,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // A drag belongs to the level it started on.
        val drag = remember(current.id) { ItemDragState() }
        drag.droppable =
            state.children.filter { it.item.acceptsChildren }.mapTo(mutableSetOf()) { it.item.id }
        drag.order = state.children.map { it.item.id }
        val scroll = rememberScrollState()
        ScrollWhileDragging(drag, scroll)

        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .onGloballyPositioned { drag.area = it }
        ) {
            Column(Modifier.fillMaxSize()) {
                PathBar(state, drag, itemActions.onOpen)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { drag.list = it }
                        .verticalScroll(scroll)
                        .padding(bottom = 16.dp),
                ) {
                    NoteCard(
                        note = current.note,
                        onEdit = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            editingNote = true
                        },
                    )
                    if (current.kind == ItemKind.Cost) {
                        CostContents(current, bills, billActions)
                    } else {
                        SetContents(state, drag, itemActions, onCreate = { creating = it })
                    }
                }
            }
            state.children.firstOrNull { it.item.id == drag.draggedId }
                ?.let { LiftedItem(it.item, drag) }
        }
    }
}

/**
 * The open item's icon and name (long-press to rename), and what can be done with it: its card on the home tab, new
 * items in a set, deleting it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CostTopBar(
    current: CostItem,
    isRoot: Boolean,
    onHome: Boolean,
    onToggleHome: () -> Unit,
    onUp: () -> Unit,
    onRename: () -> Unit,
    onCreate: (ItemKind) -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        navigationIcon = {
            if (isRoot) {
                Icon(
                    painterResource(R.drawable.ic_cost),
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 8.dp)
                        .size(28.dp),
                )
            } else {
                IconButton(onClick = onUp) {
                    Icon(
                        painterResource(R.drawable.ic_arrow_back),
                        stringResource(R.string.back)
                    )
                }
            }
        },
        title = {
            // Long-press the name to rename the item; the root keeps its name, which is what the whole tree
            // is called.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .then(
                        if (isRoot) Modifier
                        else Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = onRename,
                        )
                    ),
            ) {
                // The root's icon is already the tab's, on the left.
                if (!isRoot) {
                    Icon(
                        painterResource(itemIcon(current)),
                        null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Text(itemTitle(current), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        actions = {
            // Every item can have a card on the home tab: a cost its amount, a set its ring chart.
            IconButton(onClick = onToggleHome) {
                Icon(
                    painterResource(if (onHome) R.drawable.ic_home_filled else R.drawable.ic_home),
                    stringResource(if (onHome) R.string.home_remove else R.string.home_add),
                )
            }
            if (current.acceptsChildren) {
                IconButton(onClick = { onCreate(ItemKind.Cost) }) {
                    Icon(
                        painterResource(R.drawable.ic_note_add),
                        stringResource(R.string.cost_add_cost)
                    )
                }
                IconButton(onClick = { onCreate(ItemKind.Set) }) {
                    Icon(
                        painterResource(R.drawable.ic_create_new_folder),
                        stringResource(R.string.cost_add_set),
                    )
                }
            }
            if (current.deletable) {
                IconButton(onClick = onDelete) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        stringResource(R.string.cost_delete_item)
                    )
                }
            }
        },
    )
}

/**
 * While a row is held near the top or bottom edge of the list, scrolls the list under it, a step per frame. The finger
 * may not move meanwhile, so no drag event comes: the target is looked up again here.
 */
@Composable
private fun ScrollWhileDragging(drag: ItemDragState, scroll: ScrollState) {
    val density = LocalDensity.current
    LaunchedEffect(drag, drag.dragging) {
        if (!drag.dragging) return@LaunchedEffect
        val edge = with(density) { 56.dp.toPx() }
        val step = with(density) { 10.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val bounds = drag.boundsOf(drag.list) ?: continue
            val y = drag.pointer.y
            val delta = when {
                y in bounds.top..(bounds.top + edge) -> -step
                y in (bounds.bottom - edge)..bounds.bottom -> step
                else -> 0f
            }
            if (delta != 0f && scroll.scrollBy(delta) != 0f) drag.retarget()
        }
    }
}

/** The way to the open item; during a drag the same strip is where to drop an item to move it one level up. */
@Composable
private fun PathBar(state: CostUiState, drag: ItemDragState, onOpen: (Long) -> Unit) {
    val parent = state.parent
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (drag.dragging && parent != null) {
            MoveUpBar(
                parentTitle = itemTitle(parent),
                hovered = drag.target == DropTarget.Up,
                modifier = Modifier.onGloballyPositioned { drag.upBar = it },
            )
        } else {
            Breadcrumb(state.path, onOpen)
        }
    }
}

/** A cost's recurring bills (not on a utility's, whose bills are synced) and the list of its bills. */
@Composable
private fun CostContents(current: CostItem, bills: CostBills, actions: CostBillActions) {
    if (current.acceptsBills) {
        RecurringCard(
            recurring = bills.recurring,
            bills = bills.bills,
            taken = bills.taken,
            onAdd = actions.onAddRecurring,
            onChange = actions.onChangeRecurring,
            onStop = actions.onStopRecurring,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
    // A fixed height, about two thirds of the screen, with its own scrolling: many bills do not
    // make the page long.
    BillListCard(
        bills = bills.bills,
        provider = current.provider,
        onAdd = actions.onAdd,
        onUpdate = actions.onUpdate,
        onDelete = actions.onDelete,
        modifier = Modifier.padding(top = 16.dp),
    )
}

/** How many items the set has, and their rows, each of which can be dragged; an empty set offers to add the first. */
@Composable
private fun SetContents(
    state: CostUiState,
    drag: ItemDragState,
    actions: CostItemActions,
    onCreate: (ItemKind) -> Unit,
) {
    val parent = state.parent
    val haptics = LocalHapticFeedback.current
    Text(
        stringResource(R.string.cost_contents, state.children.size),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = 16.dp,
            end = 16.dp,
            top = 20.dp,
            bottom = 4.dp
        ),
    )
    state.children.forEachIndexed { index, child ->
        val id = child.item.id
        val dragged = drag.draggedId == id
        val gap = drag.target as? DropTarget.Before
        CostItemRow(
            child = child,
            insertion = when {
                gap == null -> Insertion.None
                gap.beforeId == id -> Insertion.Above
                gap.beforeId == null && index == state.children.lastIndex -> Insertion.Below
                else -> Insertion.None
            },
            highlight = when {
                drag.target == DropTarget.Item(id) -> RowHighlight.Hovered
                drag.dragging && !dragged && id in drag.droppable -> RowHighlight.Droppable
                else -> RowHighlight.None
            },
            modifier = Modifier
                .alpha(if (dragged) 0.3f else 1f)
                .clickable(enabled = !drag.dragging) { actions.onOpen(id) }
                // After the click: the drag sees the finger first, so letting go of a held row
                // does not open it.
                .dragSource(
                    state = drag,
                    id = id,
                    onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDrop = { item, target ->
                        when (target) {
                            is DropTarget.Item -> actions.onMove(item, target.id)
                            DropTarget.Up -> parent?.let { actions.onMove(item, it.id) }
                            is DropTarget.Before -> actions.onReorder(item, target.beforeId)
                        }
                    },
                ),
        )
    }
    when {
        state.children.isEmpty() -> EmptySet(
            onAddCost = { onCreate(ItemKind.Cost) },
            onAddSet = { onCreate(ItemKind.Set) },
        )

        state.children.size > 1 || parent != null -> Hint(stringResource(R.string.cost_drag_hint))
    }
}

private val LIFTED_HEIGHT = 48.dp

/** How far from its left edge the finger holds the lifted chip: on its icon. */
private val LIFTED_GRIP = 28.dp

/**
 * The item in the user's hand: a small chip at the finger, so the rows and the bar it can be dropped on stay visible
 * around it.
 */
@Composable
private fun LiftedItem(item: CostItem, drag: ItemDragState) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 8.dp,
        modifier = Modifier.offset {
            (drag.pointer - Offset(
                LIFTED_GRIP.toPx(),
                LIFTED_HEIGHT.toPx() / 2
            )).round()
        },
    ) {
        Row(
            Modifier
                .height(LIFTED_HEIGHT)
                .widthIn(max = 240.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(itemIcon(item)), null)
            Spacer(Modifier.width(12.dp))
            Text(
                itemTitle(item),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
