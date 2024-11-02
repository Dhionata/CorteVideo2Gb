package ffmpeg

import data.CommandRunnerImp
import data.FileUtilities
import ffprobe.FfprobeStreams
import interfaces.CommandRunner
import interfaces.Join
import interfaces.Streams
import java.io.File
import java.io.PrintWriter

class FfmpegJoin(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val stream: Streams = FfprobeStreams()
) : Join {

    override fun joinFiles(files: List<File>) {
        val concatFile = createConcatFile(files)
        val outputFileBase = FileUtilities().generateUniqueFileName(files.first())
        val outputFile = File(outputFileBase.parentFile, "${outputFileBase.nameWithoutExtension}.mp4")
        val ffmpegCommand = generateConcatenatedCommand(concatFile, outputFile)
        commandRunner.runCommand(ffmpegCommand, stream.getTotalVideoDuration(files))
        concatFile.delete() // Clean up the temporary concat file
    }

    private fun createConcatFile(files: List<File>): File {
        val concatFile = File.createTempFile("concat", ".txt")
        PrintWriter(concatFile).use { writer ->
            files.forEach { file ->
                writer.println("file '${file.absolutePath.replace("'", "'\\''")}'")
            }
        }
        return concatFile
    }

    private fun generateConcatenatedCommand(concatFile: File, outputFile: File): Array<String> {
        return arrayOf(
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
    }

}
