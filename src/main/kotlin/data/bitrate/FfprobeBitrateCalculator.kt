package data.bitrate

import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import data.command.CommandRunner
import java.io.File
import org.slf4j.LoggerFactory

class FfprobeBitrateCalculator(
    private val commandRunner: CommandRunner,
) : BitRateCalculator {
    companion object {
        private val logger = LoggerFactory.getLogger(FfprobeBitrateCalculator::class.java)
    }

    override fun calculateBitRate(file: File): Double {
        val commandArray = arrayOf(
            "ffprobe", "-v", "quiet", "-print_format", "json", "-show_streams", file.path
        )

        val jsonOutputString = commandRunner.runCommand(commandArray).second.trim()
        var videoBitrate = 0.0

        if (jsonOutputString.isBlank()) {
            logger.warn("ffprobe output is blank for ${file.name}.")
            return 0.0
        }

        try {
            val jsonElement = JsonParser.parseString(jsonOutputString)
            if (!jsonElement.isJsonObject) {
                logger.warn("ffprobe output is not a valid JSON object for ${file.name}.")
                return 0.0
            }
            val jsonObj = jsonElement.asJsonObject

            if (jsonObj.has("streams") && jsonObj.get("streams").isJsonArray) {
                val streamsArray = jsonObj.getAsJsonArray("streams")
                for (streamElement in streamsArray) {
                    if (streamElement.isJsonObject) {
                        val streamObj = streamElement.asJsonObject
                        if (streamObj.has("codec_type") && streamObj.get("codec_type").asString == "video") {
                            if (streamObj.has("bit_rate")) {
                                val bitrateJsonElement = streamObj.get("bit_rate")
                                if (bitrateJsonElement != null && !bitrateJsonElement.isJsonNull) {
                                    val bitrateStr = bitrateJsonElement.asString
                                    if (!bitrateStr.equals("N/A", ignoreCase = true)) {
                                        videoBitrate = bitrateStr.toDoubleOrNull() ?: 0.0
                                        if (videoBitrate > 0) {
                                            logger.info("Video stream bitrate (from 'bit_rate' field) for ${file.name}: $videoBitrate bps")
                                            return videoBitrate
                                        }
                                    }
                                }
                            }

                            if (streamObj.has("tags") && streamObj.get("tags").isJsonObject) {
                                val tagsObj = streamObj.getAsJsonObject("tags")
                                val bitrateTagKeys = listOf("BPS-eng", "BPS", "bit_rate")
                                for (key in bitrateTagKeys) {
                                    if (tagsObj.has(key)) {
                                        val bitrateFromTagElement = tagsObj.get(key)
                                        if (bitrateFromTagElement != null && !bitrateFromTagElement.isJsonNull) {
                                            val bitrateFromTagStr = bitrateFromTagElement.asString
                                            videoBitrate = bitrateFromTagStr.toDoubleOrNull() ?: 0.0
                                            if (videoBitrate > 0) {
                                                logger.info("Video stream bitrate (from tag '$key') for ${file.name}: $videoBitrate bps")
                                                return videoBitrate
                                            }
                                        }
                                    }
                                }
                            }
                            logger.warn("Found video stream for ${file.name} but no valid bitrate in 'bit_rate' field or common tags.")
                            break
                        }
                    }
                }
            } else {
                logger.warn("'streams' array not found or not an array in ffprobe JSON output for ${file.name}.")
            }
        } catch (e: JsonSyntaxException) {
            logger.error("Failed to parse ffprobe JSON (JsonSyntaxException) for ${file.name}. Error: ${e.message}\nOutput was: $jsonOutputString", e)
        } catch (e: IllegalStateException) {
            logger.error("JSON structure was not as expected (IllegalStateException) for ${file.name}. Error: ${e.message}\nOutput was: $jsonOutputString", e)
        } catch (e: Exception) {
            logger.error("An unexpected error occurred during bitrate calculation for ${file.name}: ${e.message}\nOutput was: $jsonOutputString", e)
        }

        if (videoBitrate <= 0) {
            logger.warn("Could not determine a valid video stream bitrate for ${file.name}. Returning 0.0.")
        }
        return videoBitrate
    }

    fun calculateOverallFileBitRate(file: File): Double {
        val commandArray = arrayOf(
            "ffprobe", "-v", "error", "-print_format", "json", "-show_format", file.path
        )
        val jsonOutputString = commandRunner.runCommand(commandArray).second.trim()
        var overallBitrate = 0.0

        if (jsonOutputString.isBlank()) {
            logger.warn("ffprobe output for overall bitrate is blank for ${file.name}.")
            return 0.0
        }

        try {
            val jsonElement = JsonParser.parseString(jsonOutputString)
            if (!jsonElement.isJsonObject) {
                logger.warn("ffprobe output for overall bitrate is not a valid JSON object for ${file.name}.")
                return 0.0
            }
            val jsonObj = jsonElement.asJsonObject

            if (jsonObj.has("format") && jsonObj.get("format").isJsonObject) {
                val formatObj = jsonObj.getAsJsonObject("format")
                if (formatObj.has("bit_rate")) {
                    val bitrateJsonElement = formatObj.get("bit_rate")
                    if (bitrateJsonElement != null && !bitrateJsonElement.isJsonNull) {
                        val bitrateStr = bitrateJsonElement.asString
                        if (!bitrateStr.equals("N/A", ignoreCase = true)) {
                            overallBitrate = bitrateStr.toDoubleOrNull() ?: 0.0
                        }
                    }
                }
            }
        } catch (e: JsonSyntaxException) {
            logger.error("Failed to parse ffprobe JSON for overall bitrate (JsonSyntaxException). File: ${file.name}. Error: ${e.message}", e)
        } catch (e: IllegalStateException) {
            logger.error("JSON structure for overall bitrate was not as expected (IllegalStateException). File: ${file.name}. Error: ${e.message}", e)
        } catch (e: Exception) {
            logger.error("An unexpected error occurred during overall bitrate calculation for ${file.name}: ${e.message}", e)
        }
        logger.info("Overall file bitrate for ${file.name}: $overallBitrate bps")
        return overallBitrate
    }
}
