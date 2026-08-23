package ui.fileSelector

import java.io.File

/**
 * Defines a contract for graphical UI dialogs that allow the user to select
 * one or more directories from the file system.
 */
interface DirectorySelector {

    /**
     * Prompts the user with a directory selection dialog.
     *
     * @param many If `true`, allows selecting multiple directories; if `false`, allows only a single directory.
     * @return A [List] containing the selected [File] directory/directories.
     * @throws ui.OperationCancelledException If the user cancels the directory selection dialog.
     */
    fun selectDirectories(many: Boolean = false): List<File>
}
