package data.streams

import data.command.CommandRunner
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import support.RecordingCommandRunner

class StreamsTest {
    private val jsonOutput =
        """
        {
          "streams": [
            {"index":"0","codec_type":"video","codec_name":"h264","width":"1920","height":"1080"},
            {"index":"1","codec_type":"audio","codec_name":"aac","channels":"2"},
            {"index":"2","codec_type":"subtitle","codec_name":"subrip"}
          ]
        }
        """.trimIndent()

    private val streams =
        object : StreamsDefault(RecordingCommandRunner(output = jsonOutput)) {
            override fun getStreamsInfo(file: File): List<Map<String, String>> {
                return parseStreams(jsonOutput)
            }
        }

    @Test
    fun getStreamsInfoParsesAllStreamEntries() {
        assertEquals(3, streams.getStreamsInfo(File("video.mkv")).size)
    }

    @Test
    fun getUnsupportedAudioStreamsFiltersOnlyUnsupportedCodecs() {
        val unsupported =
            object : StreamsDefault(RecordingCommandRunner(output = jsonOutput)) {
                override fun getStreamsInfo(file: File): List<Map<String, String>> {
                    return parseStreams(
                        """{"streams":[{"index":"1","codec_type":"audio","codec_name":"pcm_mulaw"}]}"""
                    )
                }
            }

        assertEquals(1, unsupported.getUnsupportedAudioStreams(File("video.mkv")).size)
    }

    @Test
    fun getAudioStreamsReturnsAudioOnly() {
        assertEquals(1, streams.getAudioStreams(File("video.mkv")).size)
    }

    @Test
    fun getVideoStreamsReturnsVideoOnly() {
        assertEquals(1, streams.getVideoStreams(File("video.mkv")).size)
    }

    @Test
    fun getSubtitleStreamsReturnsSubtitleOnly() {
        assertEquals(1, streams.getSubtitleStreams(File("video.mkv")).size)
    }
}
