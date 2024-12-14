package join

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.Streams
import java.io.File
import java.io.PrintWriter

class FfmpegJoin(
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val stream: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : Join {
    override fun joinFiles(files: List<File>) {
        val concatFile = createConcatFile(files)
        val outputFileBase = fileUtilities.generateUniqueFileName(files.first())
        val outputFile = File(outputFileBase.parentFile, "${outputFileBase.nameWithoutExtension}.mp4")

        val ffmpegCommand = mutableListOf<String>(
            "ffmpeg", "-f", "concat", "-safe", "0", "-i", concatFile.absolutePath, "-c", "copy", "-map", "0"
        )

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        ffmpegCommand.add(outputFile.absolutePath)

        commandRunner.runCommand(ffmpegCommand.toTypedArray(), stream.getTotalVideoDurationFromList(files))

        concatFile.delete()
    }

    private fun createConcatFile(files: List<File>): File {
        val concatFile = File.createTempFile("concat", ".txt").also { it.deleteOnExit() }

        PrintWriter(concatFile).use { writer ->
            files.forEach { file ->
                writer.println("file '${file.absolutePath.replace("'", "'\\''")}'")
            }
        }
        return concatFile
    }
}
