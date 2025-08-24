package data.streams

import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class StreamsTest {
    private val file: File = TODO("Implement Yours")
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streams: Set<Streams> = setOf(FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator))

    @Test
    fun getStreamsInfo() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getStreamsInfo(file) }
        }
    }

    @Test
    fun getVideoStreamDurationInSeconds() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getVideoStreamDurationInSeconds(file) }
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getUnsupportedAudioStreams(file) }
        }
    }

    @Test
    fun getVideoStream() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getVideoStream(file) }
        }
    }

    @Test
    fun getAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getAudioStreams(file) }
        }
    }
}
