package interfaces

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
        streamTime: Double,
    )
}
