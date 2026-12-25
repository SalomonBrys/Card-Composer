package fr.sb.card_composer

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.sb.card_composer.widget.Dropdown
import fr.sb.card_composer.widget.LabeledCheckbox

@Composable
internal fun Toolbar(
    viewer: ViewerState,
    theme: ComposerTheme,
    onThemeChange: (ComposerTheme) -> Unit,
    hideBleed: Boolean,
    onHideBleedChange: (Boolean) -> Unit,
    showSafeArea: Boolean,
    onShowSafeAreaChange: (Boolean) -> Unit,
    onExport: () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        val scrollState = rememberScrollState()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        ) {
            when (theme) {
                ComposerTheme.Light -> IconButton(onClick = { onThemeChange(ComposerTheme.Dark) }) {
                    Icon(Icons.Filled.DarkMode, null)
                }
                ComposerTheme.Dark -> IconButton(onClick = { onThemeChange(ComposerTheme.Light) }) {
                    Icon(Icons.Filled.LightMode, null)
                }
            }
            LabeledCheckbox("Hide bleed", hideBleed, onCheckedChange = onHideBleedChange)
            LabeledCheckbox("Show safe area", showSafeArea, onCheckedChange = onShowSafeAreaChange)
            CardSelector(viewer)
            IconButton(onClick = onExport) {
                Icon(Icons.Filled.SaveAlt, null)
            }
        }
        HorizontalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            style = themedScrollbarStyle(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun CardSelector(viewer: ViewerState) {
    Row {
        IconButton(
            onClick = viewer::previous,
            enabled = viewer.hasPrevious,
        ) {
            Icon(Icons.AutoMirrored.Filled.NavigateBefore, null)
        }
        Dropdown(
            value = viewer.filter,
            options = listOf(null) + viewer.filters,
            label = { it?.label ?: "All" },
            onSelect = viewer::filterBy,
            hasDividerAfter = { it == null },
            modifier = Modifier.width(192.dp),
        )
        val cards = viewer.cards
        val showsAllGroups = viewer.filter == null
        Dropdown(
            value = viewer.index,
            options = cards.indices.toList(),
            label = { if (showsAllGroups) cards[it].fullName else cards[it].name },
            onSelect = viewer::select,
            modifier = Modifier.width(384.dp),
        )
        IconButton(
            onClick = viewer::next,
            enabled = viewer.hasNext,
        ) {
            Icon(Icons.AutoMirrored.Filled.NavigateNext, null)
        }
    }
}

/** A scrollbar that is visible with both the light and dark themes. */
@Composable
internal fun themedScrollbarStyle(): ScrollbarStyle = LocalScrollbarStyle.current.copy(
    unhoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
    hoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
)
