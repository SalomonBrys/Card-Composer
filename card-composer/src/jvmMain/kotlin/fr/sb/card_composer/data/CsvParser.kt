package fr.sb.card_composer.data

/**
 * Parses a CSV string into a list of maps, where each map represents a row
 * and its keys are the headers of the CSV.
 *
 * @param csvText The CSV content as a string.
 * @param delimiter The character used to separate fields (default is ',').
 * @return A list of maps representing the CSV data.
 */
public fun parseCsv(csvText: String, delimiter: Char = ','): List<Map<String, String>> {
    val lines = mutableListOf<List<String>>()
    val currentField = StringBuilder()
    var inQuotes = false
    val currentLine = mutableListOf<String>()

    val text = csvText.replace("\r\n", "\n").replace('\r', '\n')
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
                }
            } else {
                currentField.append(c)
            }
        } else {
            when (c) {
                '"' -> inQuotes = true
                delimiter -> {
                    currentLine.add(currentField.toString())
                    currentField.clear()
                }
                '\n' -> {
                    currentLine.add(currentField.toString())
                    currentField.clear()
                    lines.add(currentLine.toList())
                    currentLine.clear()
                }
                else -> currentField.append(c)
            }
        }
        i++
    }
    
    if (currentField.isNotEmpty() || text.endsWith(delimiter)) {
        currentLine.add(currentField.toString())
    }
    if (currentLine.isNotEmpty()) {
        lines.add(currentLine.toList())
    }

    if (lines.isEmpty()) return emptyList()

    val headers = lines.first().map { it.trim() }
    val result = mutableListOf<Map<String, String>>()
    
    for (row in lines.drop(1)) {
        if (row.size == 1 && row[0].trim().isEmpty()) continue
        
        val map = mutableMapOf<String, String>()
        for (j in headers.indices) {
            map[headers[j]] = row.getOrNull(j)?.trim() ?: ""
        }
        result.add(map)
    }
    return result
}
