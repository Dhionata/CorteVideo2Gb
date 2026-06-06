package ui.userNotifier

import data.fileUtilities.FileUtilities
import java.io.File

/**
 * Class delegation wrapper for [FileUtilities] that captures the output file or
 * directory generated, storing it in [WebProgressState.generatedFile] so it can
 * be opened via the Web UI completion dialog.
 */
class WebFileUtilitiesWrapper(private val delegate: FileUtilities) : FileUtilities by delegate {
    override fun openOnExit(file: File) {
        delegate.openOnExit(file)
        WebProgressState.generatedFile = file
    }

    override fun prepareOutputDirectory(inputFile: File): File {
        val dir = delegate.prepareOutputDirectory(inputFile)
        WebProgressState.generatedFile = dir
        return dir
    }
}
