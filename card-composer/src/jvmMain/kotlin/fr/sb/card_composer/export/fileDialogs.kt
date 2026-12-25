package fr.sb.card_composer.export

import java.awt.Dialog
import java.awt.FileDialog
import java.io.FilenameFilter
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.name

/** Returns null if the user cancels. */
internal fun requestDirectory(parent: Dialog): Path? =
    if (System.getProperty("os.name").startsWith("Mac")) requestDirectoryOnMac(parent)
    else requestDirectoryWithSwing(parent)

private fun requestDirectoryWithSwing(parent: Dialog): Path? {
    val chooser = JFileChooser()
    chooser.dialogTitle = "Output Directory"
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile.absoluteFile.toPath()
}

// FileDialog is the native dialog, but it can only select directories on macOS.
private fun requestDirectoryOnMac(parent: Dialog): Path? {
    val property = "apple.awt.fileDialogForDirectories"
    val previousValue = System.getProperty(property)
    System.setProperty(property, "true")
    try {
        val dialog = FileDialog(parent, "Output Directory", FileDialog.LOAD)
        dialog.isVisible = true
        return dialog.files.singleOrNull()?.absoluteFile?.toPath()
    } finally {
        if (previousValue != null) System.setProperty(property, previousValue)
        else System.clearProperty(property)
    }
}

/** Returns null if the user cancels. */
internal fun requestPdfFile(parent: Dialog): Path? {
    val dialog = FileDialog(parent, "Output File", FileDialog.SAVE)
    dialog.filenameFilter = FilenameFilter { _, name -> name.endsWith(".pdf") }
    dialog.file = "cards.pdf"
    dialog.isVisible = true
    val file = dialog.files.singleOrNull() ?: return null
    if (file.extension.equals("pdf", ignoreCase = true)) return Path(file.absolutePath)

    // The dialog has only checked the file without its extension.
    val path = Path(file.absolutePath + ".pdf")
    if (path.exists()) {
        val answer = JOptionPane.showConfirmDialog(
            parent, "${path.name} already exists. Do you want to replace it?", "Export", JOptionPane.YES_NO_OPTION
        )
        if (answer != JOptionPane.YES_OPTION) return null
    }
    return path
}
