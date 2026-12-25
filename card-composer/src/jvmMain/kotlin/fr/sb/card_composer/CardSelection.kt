package fr.sb.card_composer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Expand
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import fr.sb.card_composer.widget.LabeledCheckbox

/** Adds or removes an element. */
private fun <T> MutableSet<T>.toggle(element: T, isPresent: Boolean) {
    if (isPresent) add(element) else remove(element)
}

/** Lets the user choose cards, by group or one by one. The [selection] contains their keys. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CardSelection(
    cards: List<Card>,
    selection: MutableSet<CardKey>,
    modifier: Modifier,
) {
    val groups = remember(cards) { cards.groupBy { it.groupKey } }
    val expandedGroups = remember { mutableStateSetOf(*groups.keys.toTypedArray()) }
    val listState = rememberLazyListState()

    Box(modifier) {
        LazyColumn(state = listState) {
            stickyHeader {
                Header(MaterialTheme.colorScheme.surfaceVariant) {
                    SelectionCheckbox(cards, selection)
                    Text("Select all", Modifier.weight(1f))
                    IconButton(onClick = { expandedGroups.addAll(groups.keys) }) {
                        Icon(Icons.Default.Expand, "Expand all")
                    }
                    IconButton(onClick = { expandedGroups.clear() }) {
                        Icon(Icons.Default.Compress, "Compress all")
                    }
                }
            }
            groups.forEach { (groupName, group) ->
                val isExpanded = groupName in expandedGroups
                if (groups.size > 1) {
                    stickyHeader {
                        Header(MaterialTheme.colorScheme.surfaceBright) {
                            IconButton(onClick = { expandedGroups.toggle(groupName, !isExpanded) }) {
                                Icon(if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                            }
                            SelectionCheckbox(group, selection)
                            Text(
                                text = groupName ?: UNGROUPED_LABEL,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
                if (isExpanded) {
                    items(group) { card ->
                        LabeledCheckbox(
                            label = card.name,
                            checked = card.key in selection,
                            onCheckedChange = { selection.toggle(card.key, it) },
                            modifier = Modifier
                                .padding(start = 16.dp)
                        )
                    }
                }
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(listState),
            style = themedScrollbarStyle(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun Header(
    color: Color,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        color = color,
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Selects all the [cards] if none is selected, or else deselects them. */
@Composable
private fun SelectionCheckbox(
    cards: List<Card>,
    selection: MutableSet<CardKey>,
) {
    val keys = cards.map { it.key }
    val selectedCount = keys.count { it in selection }
    TriStateCheckbox(
        state = when (selectedCount) {
            0 -> ToggleableState.Off
            keys.size -> ToggleableState.On
            else -> ToggleableState.Indeterminate
        },
        onClick = { if (selectedCount == 0) selection.addAll(keys) else selection.removeAll(keys.toSet()) },
    )
}
