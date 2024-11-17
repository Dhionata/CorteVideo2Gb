package dependencies.programChecker

interface ProgramChecker {
    fun isProgramInstalled(programName: String, version: String): Boolean
}
