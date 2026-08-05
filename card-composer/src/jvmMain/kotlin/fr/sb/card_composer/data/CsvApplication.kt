package fr.sb.card_composer.data

import fr.sb.card_composer.Card
import fr.sb.card_composer.cardComposerApplication
import java.nio.file.Path

/**
 * An application entrypoint tailored for data-driven card composition from a CSV file.
 * Parses the CSV at startup, maps it to cards, and passes it to the composer.
 *
 * @throws IllegalArgumentException if the CSV is malformed or contains no card rows.
 */
public fun cardComposerFromCsvApplication(
    title: String,
    csvPath: Path,
    delimiter: Char = ',',
    cardMapper: (Map<String, String>) -> Card
) {
    val cards = readCsv(csvPath, delimiter, cardMapper)
    require(cards.isNotEmpty()) { "No card rows found in $csvPath" }
    cardComposerApplication(title = title, cards = { cards })
}
