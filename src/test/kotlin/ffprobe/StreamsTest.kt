package ffprobe

import data.streams.FfprobeStreams
import data.streams.Streams
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class StreamsTest {
    private val file: File = File("C:\\Users\\xiyun\\Downloads\\Parasite.2019.MULTi.COMPLETE.UHD.BLURAY-MMCLX\\BDMV\\STREAM\\00000 merged.mp4")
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
