package data.streams

import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class StreamsTest {
    private val file: File = TODO("Implement Yours")
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streams: Streams = FfprobeStreams(timeCalculator)

    @Test
    fun getStreamsInfo() {
        Assertions.assertDoesNotThrow {
            streams.getStreamsInfo(file)
        }
    }

    @Test
    fun getDuration() {
        Assertions.assertDoesNotThrow {
            streams.getVideoStreamDurationInSeconds(file)
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.getUnsupportedAudioStreams(file)
        }
    }
}
