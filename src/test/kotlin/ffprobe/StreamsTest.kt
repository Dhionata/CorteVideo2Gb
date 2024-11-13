package ffprobe

import interfaces.Streams
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class StreamsTest {
    private val file: File = TODO("Implement your")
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
            streams.getDuration(file)
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.getUnsupportedAudioStreams(file)
        }
    }
}
