package dependencies.installer

interface ProgramInstaller {
    fun installProgram(installCommand: List<String>): Boolean
}
