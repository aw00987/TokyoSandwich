package com.github.aw00987.tokyosandwich.cost.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.data.ledger.CostItem
import com.github.aw00987.tokyosandwich.core.data.ledger.ItemKind

/** The open item's note, on a card of its own above its items. Long-press it to edit it. */
@Composable
internal fun NoteCard(note: String, onEdit: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = {}, onLongClick = onEdit),
    ) {
        Text(
            note.ifEmpty { stringResource(R.string.cost_note_placeholder) },
            style = MaterialTheme.typography.bodyMedium,
            color = if (note.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(16.dp),
        )
    }
}

private val INSERTION_LINE = 3.dp

/** How a row looks during a drag: whether the dragged item can be, or would be, dropped into it. */
internal enum class RowHighlight { None, Droppable, Hovered }

/** Where a drop would put the dragged item, drawn as a line on the row's edge. */
internal enum class Insertion { None, Above, Below }

/** A sub-item's row, the same on every level: a set shows how many items it holds, both show their note's first line. */
@Composable
internal fun CostItemRow(
    child: CostChild,
    highlight: RowHighlight,
    insertion: Insertion,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val item = child.item
    val firstLine = item.note.lineSequence().firstOrNull().orEmpty()
    val supporting = listOfNotNull(
        if (item.kind == ItemKind.Set) stringResource(
            R.string.cost_sub_items,
            child.childCount
        ) else null,
        firstLine.ifEmpty { null },
    ).joinToString(" · ").ifEmpty { null }
    ListItem(
        headlineContent = { Text(itemTitle(item), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = supporting?.let {
            {
                Text(
                    it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        leadingContent = { Icon(painterResource(itemIcon(item)), null) },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null) },
        colors = ListItemDefaults.colors(
            containerColor = when (highlight) {
                RowHighlight.None -> MaterialTheme.colorScheme.surface
                RowHighlight.Droppable -> MaterialTheme.colorScheme.surfaceContainerHigh
                RowHighlight.Hovered -> MaterialTheme.colorScheme.primaryContainer
            },
        ),
        modifier = modifier.drawWithContent {
            drawContent()
            if (insertion == Insertion.None) return@drawWithContent
            val thickness = INSERTION_LINE.toPx()
            val y = if (insertion == Insertion.Above) 0f else size.height - thickness
            drawRect(lineColor, topLeft = Offset(0f, y), size = Size(size.width, thickness))
        },
    )
}

/** The path from the root to the open item; any level above can be jumped to. */
@Composable
internal fun Breadcrumb(path: List<CostItem>, onOpen: (Long) -> Unit) {
    val scroll = rememberScrollState()
    // Keep the open item, at the end, in view.
    LaunchedEffect(path.lastOrNull()?.id, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(
        Modifier
            .horizontalScroll(scroll)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        path.forEachIndexed { index, item ->
            val last = index == path.lastIndex
            if (index > 0) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                itemTitle(item),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (last) FontWeight.Bold else FontWeight.Normal,
                color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(enabled = !last) { onOpen(item.id) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}

/** Where a dragged item is dropped to move it one level up. */
@Composable
internal fun MoveUpBar(parentTitle: String, hovered: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (hovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxSize(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_arrow_upward), null)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.cost_move_up, parentTitle),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** An empty set: says so and offers the two ways to fill it, the same as the top bar's buttons. */
@Composable
internal fun EmptySet(onAddCost: () -> Unit, onAddSet: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            stringResource(R.string.cost_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAddCost) {
                Icon(painterResource(R.drawable.ic_note_add), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.cost_add_cost))
            }
            OutlinedButton(onClick = onAddSet) {
                Icon(painterResource(R.drawable.ic_create_new_folder), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.cost_add_set))
            }
        }
    }
}

@Composable
internal fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
