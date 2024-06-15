package interfaces

import data.CommandRunnerImp
import java.io.File

interface MkvToMp4 {
    fun convertToMp4(
        inputFile: File, parentDir: File,
        commandRunner: CommandRunner = CommandRunnerImp(),
    ): String
}
