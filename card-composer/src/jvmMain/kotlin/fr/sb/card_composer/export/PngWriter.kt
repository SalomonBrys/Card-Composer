package fr.sb.card_composer.export

import fr.sb.card_composer.Card
import fr.sb.card_composer.CardFace
import fr.sb.card_composer.CardSize
import fr.sb.card_composer.backFace
import fr.sb.card_composer.frontFace
import fr.sb.card_composer.groupKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText

internal data class PngConfig(
    val withBleed: Boolean = true,
    val forcePortrait: Boolean = false,
    val pixelPerInch: Int = 300,
)

/** Exports each card face to a file in the [directory]. */
internal fun exportPng(cards: List<Card>, config: PngConfig, directory: Path): Flow<ExportProgress> =
    flow {
        val exportedCards = cards.exported()
        val faces = planPngFiles(exportedCards, directory)
        faces.map { (path, _) -> path.parent }.distinct().forEach { it.createDirectories() }
        pngManifest(exportedCards)?.let { directory.resolve("Cards.csv").writeText(it) }

        // Emits once for each written file
        val writtenFiles = channelFlow {
            faces.forEach { (path, face) ->
                launch {
                    path.writeBytes(
                        renderCardFaceBitmap(
                            name = path.nameWithoutExtension,
                            face = face,
                            bleed = if (config.withBleed) Bleed.All else Bleed.None,
                            rotation = if (config.forcePortrait && CardSize.isLandscape(face.size)) Rotation.Clockwise else null,
                            pixelPerInch = config.pixelPerInch,
                        )
                    )
                    send(Unit)
                }
            }
        }
        emitAll(
            writtenFiles
                .runningFold(0) { count, _ -> count + 1 }
                .map { ExportProgress(it, faces.size) }
        )
    }.flowOn(Dispatchers.IO)

/** Associates each face to export with its file. */
internal fun planPngFiles(cards: List<Card>, directory: Path): List<Pair<Path, CardFace>> {
    val faces = ArrayList<Pair<Path, CardFace>>()
    val backIds = HashSet<String>()
    cards.forEach { card ->
        val groupDirectory = card.groupKey?.let { directory.resolve(sanitizeFileName(it)) } ?: directory
        val cardName = sanitizeFileName(card.name)
        faces.add(groupDirectory.resolve("$cardName - Front.png") to card.frontFace)

        val backId = card.back.id
        if (backId == null) {
            faces.add(groupDirectory.resolve("$cardName - Back.png") to card.backFace)
        } else if (backIds.add(backId)) {
            // Cards of several groups can share the same back.
            faces.add(directory.resolve("Back - ${sanitizeFileName(backId)}.png") to card.backFace)
        }
    }

    // Most macOS and Windows file systems are case-insensitive.
    val conflict = faces.groupBy { (path, _) -> path.toString().lowercase() }.values.firstOrNull { it.size > 1 }
    require(conflict == null) {
        "Several cards would be exported to the same file: ${conflict!!.joinToString { (path, _) -> "'${directory.relativize(path)}'" }}"
    }
    return faces
}

/** Lists the number of copies of each card as CSV, or returns null if there is one of each. */
internal fun pngManifest(cards: List<Card>): String? {
    if (cards.all { it.count == 1 }) return null
    fun csv(vararg values: String) = values.joinToString(",", postfix = "\n") { "\"${it.replace("\"", "\"\"")}\"" }
    return csv("Group", "Name", "Count") +
            cards.joinToString("") { csv(it.groupKey.orEmpty(), it.name, it.count.toString()) }
}
