plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "+"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.PREFER_PROJECT
    repositories {
        mavenCentral()
    }
}
rootProject.name = "CorteVideo2Gb"
