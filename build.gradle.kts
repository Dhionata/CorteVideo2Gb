buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath(platform("com.fasterxml.jackson:jackson-bom:2.18.9"))
        classpath("com.fasterxml.jackson.core:jackson-core:2.18.9")
        classpath("com.fasterxml.jackson.core:jackson-databind:2.18.9")
        classpath("com.fasterxml.jackson.core:jackson-annotations:2.18.9")
    }
}

plugins {
    kotlin("jvm") version "+"
    application
    id("org.jetbrains.dokka") version "+"
}

group = "br.com.dhionata"
version = "1.11.0.1"

application {
    mainClass.set("MainKt")
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

configurations.all {
    resolutionStrategy {
        force(
            "com.fasterxml.jackson.core:jackson-core:2.18.9",
            "com.fasterxml.jackson.core:jackson-databind:2.18.9",
            "com.fasterxml.jackson.core:jackson-annotations:2.18.9",
            "com.fasterxml.jackson.module:jackson-module-kotlin:2.18.9",
            "com.fasterxml.jackson.dataformat:jackson-dataformat-xml:2.18.9"
        )
        eachDependency {
            if (requested.group.startsWith("com.fasterxml.jackson")) {
                useVersion("2.18.9")
                because("Security fix for Jackson vulnerabilities (#6, #7, #8, #9, #12, #13, #14)")
            }
        }
    }
}

dependencies {
    constraints {
        implementation("com.fasterxml.jackson.core:jackson-core:2.18.9") {
            because("Security fix for Jackson vulnerabilities (#13, #14)")
        }
        implementation("com.fasterxml.jackson.core:jackson-databind:2.18.9") {
            because("Security fix for Jackson vulnerabilities (#6, #7, #8, #9, #12)")
        }
    }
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
