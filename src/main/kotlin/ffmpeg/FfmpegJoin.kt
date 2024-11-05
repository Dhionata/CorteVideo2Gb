package ffmpeg

import data.CommandRunnerImp
import data.FileUtilitiesDefault
import ffprobe.FfprobeStreams
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.Join
import interfaces.Streams
import java.io.File
import java.io.PrintWriter

class FfmpegJoin(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val stream: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
) : Join {

    override fun joinFiles(files: List<File>) {
        val concatFile = createConcatFile(files)
        val outputFileBase = fileUtilities.generateUniqueFileName(files.first())
        val outputFile = File(outputFileBase.parentFile, "${outputFileBase.nameWithoutExtension}.mp4")

        val ffmpegCommand = arrayOf(
            "ffmpeg",
            "-f",
            "concat",
            "-safe",
            "0",
            "-i",
            concatFile.absolutePath,
            "-c",
            "copy",
            "-map",
            "0",
            outputFile.absolutePath
        )

        commandRunner.runCommand(ffmpegCommand, stream.getTotalVideoDuration(files))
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
