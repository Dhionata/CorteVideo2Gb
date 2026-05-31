package data.fileUtilities

import java.io.File

/**
 * Defines a contract for components providing various utility functions
 * related to file and directory manipulation.
 *
 * Implementations offer common operations needed when working with the file system,
 * such as ensuring unique filenames, cleaning directories, scheduling files to be
 * opened, and checking if files are empty.
 *
 * @see FileUtilitiesDefault An example implementation providing default behaviors
 *                           for these utilities.
 */
interface FileUtilities {

    /**
     * Generates a [File] object representing a unique path based on the input `file`.
     *
     * If the proposed file path already exists, the implementation typically appends
     * or increments a numerical suffix (e.g., "_1", "_2") to the base filename
     * until a non-existent path is found.
     *
     * Implementations like [FileUtilitiesDefault] may also check if the target
     * directory is writable. If not, they might redirect the output to a default
     * location (e.g., the user's "Videos" directory) before ensuring uniqueness.
     *
     * @param file The desired base file path. The actual returned path might differ
     *             in name or parent directory if conflicts or permission issues exist.
     * @return A [File] object representing a path that did not exist at the time of
     *         generation. Note that this doesn't guarantee the file won't be created
     *         by another process immediately after.
     * @see FileUtilitiesDefault.generateUniqueFileName
     */
    fun generateUniqueFileName(file: File): File

    /**
     * Deletes all files directly contained within the specified directory `directory`.
     *
     * This operation is typically non-recursive; it does not delete subdirectories
     * or files within those subdirectories. It also does not delete the directory
     * `directory` itself.
     *
     * @param directory The directory whose immediate contents (files) should be deleted.
     * @see FileUtilitiesDefault.clearDirectory
     */
    fun clearDirectory(directory: File)

    /**
     * Schedules the specified file or directory to be opened using the system's
     * default application when the Java Virtual Machine (JVM) terminates normally.
     *
     * This is often used to automatically show the user the result of an operation
     * (e.g., an output directory or a generated file) after the application closes.
     * The actual opening relies on [java.awt.Desktop.open] and system support.
     *
     * @param file The file or directory to be opened on JVM exit.
     * @see FileUtilitiesDefault.openOnExit
     * @see java.lang.Runtime.addShutdownHook
     * @see java.awt.Desktop.open
     */
    fun openOnExit(file: File)

    /**
     * Checks if the given `file` is effectively empty.
     *
     * Based on the implementation in [FileUtilitiesDefault], this typically checks
     * if the file has a length of zero bytes. If `file` is a directory, it might
     * check if the directory contains any files with non-zero length.
     *
     * @param file The file or directory to check for emptiness.
     * @return `true` if the file has zero length or the directory contains no
     *         files with content, `false` otherwise.
     * @see FileUtilitiesDefault.areItEmpty
     */
    fun areItEmpty(file: File): Boolean

    /**
     * Creates a directory based on the input file's name and schedules it to be opened on application exit.
     *
     * The directory is created in the same parent directory as the `inputFile`. The new directory's name
     * will be the same as the `inputFile`'s name, but without the extension.
     * If the directory already exists, it is not modified. If it doesn't exist, it is created.
     * The created directory is then scheduled to be opened when the JVM terminates.
     *
     * @param inputFile The file to use as a base for the output directory's name and location.
     * @return A [File] object representing the created or existing directory.
     * @throws IllegalStateException if the directory cannot be created.
     * @see FileUtilitiesDefault.prepareOutputDirectory
     */
    fun prepareOutputDirectory(inputFile: File): File

    /**
     * Checks if there is enough usable disk space in the destination directories of the given files
     * to write a specified amount of data.
     *
     * This evaluates whether the required space in bytes is less than or equal to the minimum
     * usable space available among the parent directories of the provided files.
     *
     * @param requiredSpaceBytes The required space in bytes.
     * @param files A collection of files whose destination directories will be checked.
     * @param requiredTempSpaceBytes The optional required space on the temporary disk in bytes. Defaults to 0.
     * @return `true` if there is enough space, `false` otherwise.
     * @see FileUtilitiesDefault.hasEnoughSpace
     */
    fun hasEnoughSpace(requiredSpaceBytes: Long, files: Collection<File>, requiredTempSpaceBytes: Long = 0L): Boolean
}

