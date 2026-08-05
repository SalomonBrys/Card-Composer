package fr.sb.card_composer.data

import fr.sb.card_composer.Card
import java.nio.file.Path
import kotlin.io.path.readText

/**
 * Reads a CSV string and maps each row to a custom object.
 */
public fun <T> readCsv(
    csvText: String,
    delimiter: Char = ',',
    mapper: (Map<String, String>) -> T
): List<T> {
    return parseCsv(csvText, delimiter).map(mapper)
}

/**
 * Reads a CSV file and maps each row to a custom object.
 */
public fun <T> readCsv(
    path: Path,
    delimiter: Char = ',',
    mapper: (Map<String, String>) -> T
): List<T> {
    return readCsv(path.readText(), delimiter, mapper)
}

/**
 * Convenience function to read a CSV file and map each row directly to a [Card].
 * This enables a data-driven workflow where card configurations are stored in spreadsheets.
 */
public fun mapCardsFromCsv(
    csvPath: Path,
    delimiter: Char = ',',
    cardMapper: (Map<String, String>) -> Card
): List<Card> {
    return readCsv(csvPath, delimiter, cardMapper)
}

/**
 * Convenience function to read a CSV string and map each row directly to a [Card].
 */
public fun mapCardsFromCsv(
    csvText: String,
    delimiter: Char = ',',
    cardMapper: (Map<String, String>) -> Card
): List<Card> {
    return readCsv(csvText, delimiter, cardMapper)
}
