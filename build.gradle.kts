buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("com.fasterxml.jackson.core:jackson-core:+")
    }
}

plugins {
    kotlin("jvm") version "+"
    application
    id("org.jetbrains.dokka") version "+"
}

group = "br.com.dhionata"
version = "1.9.0.0"

application {
    mainClass.set("MainKt")
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

dependencies {
    implementation(kotlin("stdlib"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:+")
    implementation("com.google.code.gson:gson:+")
    implementation("org.slf4j:slf4j-api:+")
    implementation("ch.qos.logback:logback-classic:+")
    implementation("com.formdev:flatlaf:+")
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "MainKt"
    }

    configurations["runtimeClasspath"].forEach { file: File ->
        from(zipTree(file.absoluteFile))
    }
}

tasks.dokkaGeneratePublicationHtml {
    outputDirectory.set(layout.buildDirectory.dir("dokka"))
}

kotlin {
    jvmToolchain(25)
}
