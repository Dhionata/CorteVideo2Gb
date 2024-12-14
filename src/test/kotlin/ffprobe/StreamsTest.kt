package ffprobe

import data.streams.FfprobeStreams
import data.streams.Streams
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class StreamsTest {
    private val file: File = TODO("Implement Yours")
    private val streams: Streams = FfprobeStreams()

    @Test
    fun getStreamsInfo() {
        Assertions.assertDoesNotThrow {
            streams.getStreamsInfo(file)
        }
    }

    @Test
    fun getDuration() {
        Assertions.assertDoesNotThrow {
            streams.getVideoDurationInSeconds(file)
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.getUnsupportedAudioStreams(file)
        }
    }
}
