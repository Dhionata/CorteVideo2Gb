package video.reencode.hdr.pipeline

import data.command.CommandRunner
import java.io.File

/** Extracts a Dolby Vision RPU and therefore verifies that the input really carries DoVi data. */
class DoviRpuExtractor(
    commandRunner: CommandRunner,
) {
    private val executor = HdrCommandExecutor(commandRunner)

    fun extract(doviTool: File, hevc: File, destination: File) {
        executor.run(
            listOf(
                doviTool.absolutePath,
                "extract-rpu",
                hevc.absolutePath,
                "-o",
                destination.absolutePath,
            )
        )
        check(destination.isFile && destination.length() > 0L) {
            "O arquivo HEVC não contém um RPU Dolby Vision utilizável."
        }
    }
}
