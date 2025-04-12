package video.codecs

import java.io.IOException // For context on potential errors

/**
 * Defines a contract for components responsible for discovering and providing
 * a list of available media encoders supported by the underlying system or a
 * specific tool (like FFmpeg).
 *
 * Implementations typically query the system or tool to generate this list dynamically.
 *
 * @see FfmpegCodecsProvider An example implementation that executes the
 *                           `ffmpeg -encoders` command and parses its output.
 */
interface CodecsProvider {

    /**
     * Retrieves a list of names for media encoders available in the environment.
     *
     * Implementations like [FfmpegCodecsProvider] typically achieve this by
     * executing an external command (e.g., `ffmpeg -encoders`) and parsing
     * its output to extract the names of the encoders listed.
     *
     * The operation might fail if the underlying tool (like FFmpeg) is not
     * found or encounters an error during execution. Implementations should
     * handle such exceptions appropriately (e.g., returning an empty array
     * or logging the error, as seen in [FfmpegCodecsProvider]).
     *
     * @return An [Array] of [String] objects, where each string represents the
     *         name of an available encoder (e.g., "libx264", "aac", "av1_nvenc")
     *         as recognized by the underlying implementation. Returns an empty
     *         array or potentially throws an exception if the list cannot be
     *         retrieved.
     * @throws IOException if an I/O error occurs when interacting with an
     *                     external process. Other exceptions might occur
     *                     depending on the implementation details.
     * @see FfmpegCodecsProvider.getAvailableCodecs
     */
    fun getAvailableCodecs(): Array<String>
}
