package data.command

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
    ): Pair<Int, String>
}
