package fr.sb.card_composer.data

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
