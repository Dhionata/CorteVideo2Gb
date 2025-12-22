package data.streams.file

import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import java.io.File
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory

class SimplifiedMediaFileTest {
    private val logger = LoggerFactory.getLogger(SimplifiedMediaFileTest::class.java)
    private val file: File = File("src/test/resources/test.mkv")
    private val streamsImplementations: Set<Streams> = setOf(FfprobeStreams(), MediainfoStreams())

    @Test
    fun createFromProvidersTest() {
        logger.info("Starting createFromProvidersTest with file: ${file.absolutePath}")
        val allRawStreams = streamsImplementations.flatMap {
            try {
                logger.info("Getting streams info from ${it::class.simpleName}")
                val info = it.getStreamsInfo(file)
                logger.info("Got ${info.size} streams from ${it::class.simpleName}")
                info
            } catch (e: Exception) {
                logger.error("Error getting streams from ${it::class.simpleName}", e)
                emptyList()
            }
        }

        val generalInfoMaps = allRawStreams.filter { it.containsKey("format_name") || it["@type"] == "General" }
        logger.info("Found ${generalInfoMaps.size} general info maps")
        Assertions.assertFalse(generalInfoMaps.isEmpty(), "Should have found general info maps")

        val providers = generalInfoMaps.map { SimplifiedMediaFile(it, file) }
        logger.info("Created ${providers.size} SimplifiedMediaFile providers")
        Assertions.assertFalse(providers.isEmpty(), "Should have created providers")

        val simplifiedMediaFile = SimplifiedMediaFile.createFromProviders(providers, file)

        logger.info("SimplifiedMediaFile created: $simplifiedMediaFile")
        logger.info("Duration: ${simplifiedMediaFile.duration}")
        logger.info("Format: ${simplifiedMediaFile.formatName}")
        logger.info("Bitrate: ${simplifiedMediaFile.bitrate}")

        Assertions.assertNotNull(simplifiedMediaFile.duration, "Duration should not be null")
        Assertions.assertNotNull(simplifiedMediaFile.formatName, "Format name should not be null")
    }
}
