package fr.sb.card_composer.data

/**
 * Parses a CSV string into a list of maps, where each map represents a row
 * and its keys are the headers of the CSV.
 *
 * Unquoted fields are trimmed, as is whitespace surrounding a quoted section;
 * text inside the quotes is preserved verbatim, so leading and trailing
 * whitespace can be expressed by quoting.
 *
 * @param csvText The CSV content as a string.
 * @param delimiter The character used to separate fields (default is ',').
 * @return A list of maps representing the CSV data.
 * @throws IllegalArgumentException if the CSV is malformed: an unterminated
 * quote, or a row with more non-empty fields than the header declares.
 */
public fun parseCsv(csvText: String, delimiter: Char = ','): List<Map<String, String>> {
    val lines = mutableListOf<List<String>>()
    val currentField = StringBuilder()
    var inQuotes = false
    var quotedField = false
    var quotedEnd = -1
    val currentLine = mutableListOf<String>()

    fun endField() {
        val value = when {
            !quotedField -> currentField.toString().trim()
            quotedEnd >= 0 && currentField.substring(quotedEnd).isBlank() -> currentField.substring(0, quotedEnd)
            else -> currentField.toString()
        }
        currentLine.add(value)
        currentField.clear()
        quotedField = false
        quotedEnd = -1
    }

    val text = csvText.removePrefix("﻿").replace("\r\n", "\n").replace('\r', '\n')
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (inQuotes) {
            if (c == '"') {
                if (i + 1 < text.length && text[i + 1] == '"') {
                    currentField.append('"')
                    i++
                } else {
                    inQuotes = false
                    quotedEnd = currentField.length
                }
            } else {
                currentField.append(c)
            }
        } else {
            when (c) {
                '"' -> {
                    inQuotes = true
                    if (currentField.isBlank()) currentField.clear()
                    quotedField = true
                }
                delimiter -> endField()
                '\n' -> {
                    endField()
                    lines.add(currentLine.toList())
                    currentLine.clear()
                }
                else -> currentField.append(c)
            }
        }
        i++
    }

    require(!inQuotes) { "Unterminated quote in CSV" }

    if (currentField.isNotEmpty() || quotedField || text.endsWith(delimiter)) {
        endField()
    }
    if (currentLine.isNotEmpty()) {
        lines.add(currentLine.toList())
    }

    if (lines.isEmpty()) return emptyList()

    val headers = lines.first()
    val result = mutableListOf<Map<String, String>>()

    for (row in lines.drop(1)) {
        if (row.size == 1 && row[0].isEmpty()) continue

        require(row.size <= headers.size || row.drop(headers.size).all { it.isEmpty() }) {
            "Row has ${row.size} fields but the header declares ${headers.size}: $row"
        }

        val map = mutableMapOf<String, String>()
        for (j in headers.indices) {
            map[headers[j]] = row.getOrNull(j) ?: ""
        }
        result.add(map)
    }
    return result
}
