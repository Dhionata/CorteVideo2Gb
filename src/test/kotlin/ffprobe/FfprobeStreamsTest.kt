package ffprobe

import interfaces.Streams
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class FfprobeStreamsTest {
    private val file: File = TODO("Implement your")
    private val ffprobeStreams: Streams = FfprobeStreams()

    @Test
    fun getStreamsInfo() {
        Assertions.assertDoesNotThrow {
            ffprobeStreams.getStreamsInfo(file)
        }
    }

    @Test
    fun getDuration() {
        Assertions.assertDoesNotThrow {
            ffprobeStreams.getDuration(file)
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            ffprobeStreams.getUnsupportedAudioStreams(file)
        }
    }
}
