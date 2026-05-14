package mp4.converter

import audio.flac.AudioStreamToFlac
import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.video.SimplifiedVideoStream
import data.timeCalculator.DefaultTimeCalculator
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.StaticStreams
import data.MediaAnalyser

class ConverterMp4Test {
    @Test
    fun convertToMp4ReturnsOriginalFileWhenAlreadyCompatible() {
        val inputFile = File("sample.mp4")

        val converter =
            FfmpegConverterMp4(
                commandRunner =
                    object : CommandRunner {
                        override fun runCommand(
                            command: Array<String>,
                            workingDirectory: File?,
                            totalDuration: Double?,
                            totalFrames: Long?,
                        ): Pair<Int, String> {
                            throw AssertionError("No command should run for compatible MP4 files.")
                        }
                    },
                audioStreamToFlac =
                    object : AudioStreamToFlac {
                        override fun convertToFlac(
                            streamsToConvert: List<data.streams.audio.AudioStream>,
                            originalFile: File,
                        ): Map<String, File> = emptyMap()

                        override fun convertSpecificStreamToFLAC(
                            inputFile: File,
                            streamIndexToConvert: String,
                        ): File? = null

                        override fun mapAudioStreams(
                            allAudioStreams: List<data.streams.audio.AudioStream>,
                            flacFiles: Map<String, File>,
                            commandList: MutableList<String>,
                        ) = Unit
                    },
                videoFlacCombiner =
                    object : video.combine.VideoFlacCombiner {
                        override fun combine(
                            videoFile: File,
                            flacFiles: Map<String, File>,
                            analysisResult: MediaAnalysisResult,
                        ): File = videoFile
                    },
                fileUtilities = FileUtilitiesDefault(),
                mediaAnalyser =
                    MediaAnalyser(
                        setOf(
                            StaticStreams(
                                listOf(
                                    mapOf(
                                        "format_name" to "mp4",
                                        "duration" to "00:00:10.000"
                                    ),
                                    mapOf(
                                        "index" to "0",
                                        "codec_type" to "video",
                                        "codec_name" to "h264"
                                    ),
                                    mapOf(
                                        "index" to "1",
                                        "codec_type" to "audio",
                                        "codec_name" to "aac"
                                    )
                                )
                            )
                        )
                    ),
                timeCalculator = DefaultTimeCalculator()
            )

        val result = converter.convertToMp4(inputFile)

        assertEquals(inputFile, result.first)
        assertTrue(result.second.audioStreams.isNotEmpty())
    }
}
