package video.reencode.hdr.detector

import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.subtitle.SubtitleStream
import data.streams.video.VideoStream
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import video.reencode.hdr.HdrType
import java.io.File

class DefaultHdrDetectorTest {
    @Test
    fun `normalizes PQ and BT 2020 metadata to HDR10`() {
        val detector = DefaultHdrDetector(
            setOf(
                DetectorStreams(
                    listOf(
                        mapOf(
                            "codec_type" to "video",
                            "color_transfer" to "PQ",
                            "color_primaries" to "BT.2020",
                            "bits_per_raw_sample" to "10",
                        )
                    )
                )
            )
        )

        assertEquals(HdrType.HDR10, detector.detectHdrType(File("sample.mkv")))
    }

    @Test
    fun `format metadata is detected even without transfer tags`() {
        val detector = DefaultHdrDetector(
            setOf(
                DetectorStreams(
                    listOf(
                        mapOf(
                            "codec_type" to "video",
                            "hdr_format" to "Dolby Vision Profile 8.1",
                            "bits_per_raw_sample" to "10",
                        )
                    )
                )
            )
        )

        assertEquals(HdrType.DOLBY_VISION, detector.detectHdrType(File("sample.mkv")))
    }

    @Test
    fun `unknown is returned for ten bit video without identifiable HDR metadata`() {
        val detector = DefaultHdrDetector(
            setOf(
                DetectorStreams(
                    listOf(
                        mapOf(
                            "codec_type" to "video",
                            "bits_per_raw_sample" to "10",
                        )
                    )
                )
            )
        )

        assertEquals(HdrType.UNKNOWN, detector.detectHdrType(File("sample.mkv")))
    }

    private class DetectorStreams(
        private val streams: List<Map<String, String>>,
        private val frameMetadata: List<String> = emptyList(),
    ) : Streams {
        override fun getStreamsInfo(file: File): List<Map<String, String>> = streams

        override fun getAudioStreams(file: File): List<AudioStream> = emptyList()

        override fun getUnsupportedAudioStreams(file: File): List<AudioStream> = emptyList()

        override fun getVideoStreams(file: File): List<VideoStream> = emptyList()

        override fun getSubtitleStreams(file: File): List<SubtitleStream> = emptyList()

        override fun getFrameLevelHdrMetadata(file: File): List<String> = frameMetadata
    }
}
