package fr.sb.card_composer.export

private val forbiddenCharacters = Regex("""[\\/:*?"<>|\p{Cntrl}]""")

/** Replaces what is not allowed in a file name on macOS, Linux or Windows. */
internal fun sanitizeFileName(name: String): String {
    val sanitized = name.replace(forbiddenCharacters, "_").trimEnd('.', ' ')
    return sanitized.ifEmpty { "_" }
}
