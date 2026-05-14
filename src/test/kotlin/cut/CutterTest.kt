package cut

import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilitiesDefault
import data.streams.file.SimplifiedMediaFile
import data.streams.video.SimplifiedVideoStream
import data.timeCalculator.DefaultTimeCalculator
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import mp4.converter.ConverterMp4
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CutterTest {
    @Test
    fun cutCreatesSegmentsWhenInputExceedsSizeLimit() {
        val tempDir = Files.createTempDirectory("cutter").toFile()
        val inputFile = File(tempDir, "input.mkv").apply { writeBytes(ByteArray(10)) }
        val convertedFile =
            File(tempDir, "converted.mp4").also { file ->
                RandomAccessFile(file, "rw").use { it.setLength(FfmpegCutter.MAX_FILE_SIZE_BYTES + 1024) }
            }

        val converter =
            object : ConverterMp4 {
                override fun convertToMp4(file: File): Pair<File, MediaAnalysisResult> {
                    return Pair(
                        convertedFile,
                        MediaAnalysisResult(
                            SimplifiedMediaFile(
                                originalFile = convertedFile,
                                duration = "00:00:10.000",
                                bitrate = "1600000"
                            ),
                            listOf(SimplifiedVideoStream(index = "0", bitrate = "1200000")),
                            emptyList(),
                            emptyList()
                        )
                    )
                }
            }

        val commandRunner =
            object : CommandRunner {
                override fun runCommand(
                    command: Array<String>,
                    workingDirectory: File?,
                    totalDuration: Double?,
                    totalFrames: Long?,
                ): Pair<Int, String> {
                    val outputPattern = command.last()
                    File(outputPattern.replace("%0d", "0")).writeBytes(ByteArray(10))
                    return Pair(0, "")
                }
            }

        val cutter =
            FfmpegCutter(
                timeCalculator = DefaultTimeCalculator(),
                converterMp4 = converter,
                commandRunner = commandRunner,
                fileUtilities = FileUtilitiesDefault()
            )

        assertDoesNotThrow { cutter.cut(inputFile) }
        assertTrue(File(tempDir, convertedFile.nameWithoutExtension).listFiles()?.isNotEmpty() == true)
    }
}
