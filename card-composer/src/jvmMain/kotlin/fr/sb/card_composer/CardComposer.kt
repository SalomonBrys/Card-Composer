package fr.sb.card_composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberDialogState
import androidx.compose.ui.window.rememberWindowState
import fr.sb.card_composer.export.PdfExporter
import fr.sb.card_composer.export.PngExporter
import fr.sb.card_composer.theme.AppDarkScheme
import fr.sb.card_composer.theme.AppLightScheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow


public enum class ComposerTheme {
    Light,
    Dark,
}

public enum class ComposerKeyEvent {
    Next, Previous,
}

/** Creates a keyboard handler for a window, which calls [onEvent] when an arrow key is pressed. */
public fun composerKeyEventHandler(onEvent: (ComposerKeyEvent) -> Unit): (KeyEvent) -> Boolean = handler@{
    if (it.type != KeyEventType.KeyDown) return@handler false
    val event = when (it.key) {
        Key.DirectionRight, Key.DirectionDown -> ComposerKeyEvent.Next
        Key.DirectionLeft, Key.DirectionUp -> ComposerKeyEvent.Previous
        else -> return@handler false
    }
    onEvent(event)
    true
}

@Deprecated(
    "Use composerKeyEventHandler, which does not depend on a flow.",
    ReplaceWith("composerKeyEventHandler { tryEmit(it) }"),
)
public fun MutableSharedFlow<ComposerKeyEvent>.keyEventHandler(): (KeyEvent) -> Boolean =
    composerKeyEventHandler { tryEmit(it) }

public fun cardComposerApplication(
    title: String,
    cards: @Composable () -> List<Card>,
): Unit = application {
    val keyEventFlow = remember { MutableSharedFlow<ComposerKeyEvent>(extraBufferCapacity = 1) }

    Window(
        onCloseRequest = ::exitApplication,
        state = rememberWindowState(width = 1400.dp, height = 800.dp),
        title = title,
        onKeyEvent = remember { composerKeyEventHandler { keyEventFlow.tryEmit(it) } },
    ) {
        CardComposer(
            cards = cards(),
            keyEvents = keyEventFlow,
        )
    }
}

@Composable
public fun CardComposer(
    cards: List<Card>,
    keyEvents: Flow<ComposerKeyEvent>,
    defaultTheme: ComposerTheme = ComposerTheme.Dark,
) {
    val viewer = rememberViewerState(cards)
    LaunchedEffect(viewer, keyEvents) {
        keyEvents.collect {
            when (it) {
                ComposerKeyEvent.Next -> viewer.next()
                ComposerKeyEvent.Previous -> viewer.previous()
            }
        }
    }

    var theme by remember { mutableStateOf(defaultTheme) }
    var showExportDialog by remember { mutableStateOf(false) }
    // Kept here so that the settings are not lost when the dialog is closed.
    val exporters = remember { listOf(PngExporter(), PdfExporter()) }

    MaterialTheme(
        colorScheme = when (theme) {
            ComposerTheme.Light -> AppLightScheme
            ComposerTheme.Dark -> AppDarkScheme
        }
    ) {
        Surface {
            if (cards.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text("There is no card to display")
                }
            } else {
                Viewer(
                    viewer = viewer,
                    theme = theme,
                    onThemeChange = { theme = it },
                    onExport = { showExportDialog = true },
                )
            }
        }

        if (showExportDialog) {
            DialogWindow(
                onCloseRequest = { showExportDialog = false },
                state = rememberDialogState(width = 500.dp, height = 500.dp),
                title = "Export",
            ) {
                Export(
                    cards = cards,
                    exporters = exporters,
                    window = window,
                )
            }
        }
    }
}

@Composable
private fun Viewer(
    viewer: ViewerState,
    theme: ComposerTheme,
    onThemeChange: (ComposerTheme) -> Unit,
    onExport: () -> Unit,
) {
    var hideBleed by remember { mutableStateOf(false) }
    var showSafeArea by remember { mutableStateOf(true) }

    Column(Modifier.fillMaxSize()) {
        Toolbar(
            viewer = viewer,
            theme = theme,
            onThemeChange = onThemeChange,
            hideBleed = hideBleed,
            onHideBleedChange = { hideBleed = it },
            showSafeArea = showSafeArea,
            onShowSafeAreaChange = { showSafeArea = it },
            onExport = onExport,
        )
        Row {
            val card = viewer.cards[viewer.index]
            listOf(
                card.frontFace to Alignment.CenterEnd,
                card.backFace to Alignment.CenterStart,
            ).forEach { (face, alignment) ->
                CardPreview(
                    face = face,
                    hideBleed = hideBleed,
                    showSafeArea = showSafeArea,
                    contentAlignment = alignment,
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                )
            }
        }
    }
}
