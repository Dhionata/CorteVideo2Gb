package mp4.extension

import java.io.File

/**
 * Defines a contract for components responsible for changing the file extension
 * of a given file, specifically targeting the `.mp4` extension.
 *
 * Implementations handle the file system operation required to rename the file.
 *
 * @see ChangeExtensionDefault An example implementation using [File.renameTo].
 */
interface ChangeExtension {

    /**
     * Attempts to change the extension of the specified file to `.mp4`.
     *
     * Implementations like [ChangeExtensionDefault] typically use the underlying
     * file system's rename functionality. The new filename is constructed using
     * the original file's name without its extension, appended with `.mp4`.
     *
     * **Note:** The success of the rename operation depends on file system permissions
     * and whether the file is currently in use.
     *
     * @param file The [File] whose extension needs to be changed.
     * @return `true` if the file was successfully renamed to have the `.mp4` extension,
     *         `false` otherwise (e.g., if the rename operation failed at the OS level).
     * @throws Exception Implementations might throw exceptions if errors occur during
     *                   the renaming process (e.g., due to I/O errors or security restrictions),
     *                   as seen in [ChangeExtensionDefault] which catches and re-throws.
     * @see ChangeExtensionDefault.changeExtension
     * @see File.renameTo
     */
    fun changeExtension(file: File): Boolean
}
