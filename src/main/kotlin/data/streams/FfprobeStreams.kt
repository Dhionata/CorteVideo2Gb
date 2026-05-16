package data.streams

import data.command.CommandRunner
import java.io.File
import org.slf4j.LoggerFactory

/**
 * FFprobe-based implementation for extracting stream information.
 *
 * This class extends [StreamsDefault] and uses the `ffprobe` command-line tool with JSON output
 * to gather detailed metadata about the media file and its streams.
 *
 * @property commandRunner Service used to execute the external ffprobe command.
 */
class FfprobeStreams(commandRunner: CommandRunner) : StreamsDefault(commandRunner) {
    companion object {
        private val logger = LoggerFactory.getLogger(FfprobeStreams::class.java)
    }

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        logger.info("Getting streams info for ${file.name} using ffprobe.")
        val command = arrayOf(
            "ffprobe", "-loglevel", "0", "-print_format", "json", "-show_streams", file.path
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

    /*  override fun getFrameLevelHdrMetadata(file: File): List<String> {
         logger.info("Analyzing frame-level HDR metadata for ${file.name} using ffprobe.")
         // Use -show_frames to inspect frame side data, limiting to the first few video frames to save time.
         // -read_intervals "%+1" reads only the first interval (e.g., first second or first few frames depending on interpretation, but usually requires duration).
         // A safer approach for "just check if it exists" is to read a small number of frames.
         // We look for "side_data_type" which might contain "Mastering Display Metadata" or "Content Light Level Metadata".

         val command = arrayOf(
             "ffprobe",
             "-v", "error",
             "-select_streams", "v:0",
             "-show_frames",
             "-read_intervals", "%+#1", // Read only the first packet/frame batch
             "-print_format", "json",
             file.path
         )

         try {
             val (exitCode, output) = commandRunner.runCommand(command)
             if (exitCode != 0) {
                 logger.warn("ffprobe frame analysis failed with exit code $exitCode")
                 return emptyList()
             }

             val sideDataTypes = mutableListOf<String>()

             // Simple string parsing to avoid heavy JSON dependency if not already present/configured for this specific structure
             // or we can reuse a JSON parser if available. Assuming simple string search for now as a robust fallback.
             if (output.contains("Mastering Display Metadata", ignoreCase = true)) {
                 sideDataTypes.add("Mastering Display Metadata")
             }
             if (output.contains("Content Light Level Metadata", ignoreCase = true)) {
                 sideDataTypes.add("Content Light Level Metadata")
             }
             if (output.contains("DOVI configuration record", ignoreCase = true)) {
                 sideDataTypes.add("Dolby Vision")
             }
             if (output.contains("HDR10+ Metadata", ignoreCase = true)) {
                 sideDataTypes.add("HDR10+")
             }

             return sideDataTypes
         } catch (e: Exception) {
             logger.error("Error analyzing frame-level HDR metadata", e)
             return emptyList()
         }
     } */
}
