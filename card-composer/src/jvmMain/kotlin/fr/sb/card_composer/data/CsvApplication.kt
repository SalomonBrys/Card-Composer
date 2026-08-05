package fr.sb.card_composer.data

import androidx.compose.runtime.remember
import fr.sb.card_composer.Card
import fr.sb.card_composer.cardComposerApplication
import java.nio.file.Path

/**
 * An application entrypoint tailored for data-driven card composition from a CSV file.
 * Automatically parses the CSV at startup, maps it to cards, and passes it to the composer.
 */
public fun cardComposerFromCsvApplication(
    title: String,
    csvPath: Path,
    delimiter: Char = ',',
    cardMapper: (Map<String, String>) -> Card
) {
    cardComposerApplication(title = title, cards = {
        // We use `remember` to only parse the CSV once during the initial composition.
        // It provides the required `List<Card>` synchronously to ensure `CardComposer` 
        // doesn't receive an empty list which would crash the UI.
        remember(csvPath) {
            mapCardsFromCsv(csvPath, delimiter, cardMapper)
        }
    })
}
