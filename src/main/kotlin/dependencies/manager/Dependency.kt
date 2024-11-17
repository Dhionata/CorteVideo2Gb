package dependencies.manager

data class Dependency(
    val name: String,
    val command: String,
    val version: String,
    val installArgs: List<String>,
)
