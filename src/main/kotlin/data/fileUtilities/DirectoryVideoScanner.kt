package data.fileUtilities

import java.io.File

/**
 * Defines a contract for scanning directories and files recursively to discover
 * supported video files.
 */
interface DirectoryVideoScanner {

    /**
     * Scans the provided [sources] (which can be directories or files) recursively and
     * returns a list of all matching supported video files.
     *
     * @param sources A collection of [File] items (files or directories) to scan.
     * @return A sorted, deduplicated [List] of non-empty supported video [File]s.
     */
    fun scanForVideoFiles(sources: Collection<File>): List<File>
}
