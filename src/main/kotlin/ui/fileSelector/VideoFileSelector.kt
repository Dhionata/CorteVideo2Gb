package ui.fileSelector

import java.io.File

/**
 * Defines a contract for components responsible for allowing the user to select
 * one or more video files from the file system.
 *
 * Implementations are expected to:
 * - Provide a mechanism for file selection (e.g., a graphical file chooser).
 * - Handle single or multiple file selection based on the `many` parameter.
 * - Potentially perform validation on selected files (e.g., check if they are empty,
 *   check file size or type, possibly influenced by the `ignoreSize` parameter).
 * - Handle user cancellation of the selection process (which might involve
 *   exiting the application, as seen in [JFileChooserVideoFileSelector]).
 * - Return a list of the successfully selected and validated files.
 *
 * @see JFileChooserVideoFileSelector An example implementation using Swing's JFileChooser.
 */
interface VideoFileSelector {

    /**
     * Initiates the file selection process for the user.
     *
     * @param many If `true`, allows the user to select multiple files.
     *             If `false` (default), allows selection of only a single file.
     * @param ignoreSize If `true`, implementations might bypass certain size or type
     *                   validations that would normally occur. If `false` (default),
     *                   standard validations (like checking for non-empty files or
     *                   specific size/type constraints as implemented) should apply.
     * @return A [List] containing the [File] objects selected by the user that passed
     *         any implemented validation checks. The list will contain one file if
     *         `many` is false, or potentially multiple files if `many` is true.
     * @throws RuntimeException Implementations might throw exceptions under certain
     *                          error conditions (e.g., if file selection fails unexpectedly).
     *                          Note: Implementations like [JFileChooserVideoFileSelector]
     *                          might also terminate the application (`exitProcess`) if the
     *                          user cancels the selection.
     */
    fun selectVideoFiles(many: Boolean = false, ignoreSize: Boolean = false): List<File>
}
