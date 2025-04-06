package data.command

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
        totalDuration: Double = 0.0,
    ): Pair<Int, String>
}
