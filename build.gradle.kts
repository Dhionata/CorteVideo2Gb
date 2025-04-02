import groovy.xml.dom.DOMCategory.attributes
import jdk.tools.jlink.resources.plugins
import org.gradle.api.file.DuplicatesStrategy

plugins {
    kotlin("jvm") version "+"
}

group = "br.com.dhionata"
version = "1.4.1"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
    implementation("com.google.code.gson:gson:+")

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

kotlin {
    jvmToolchain(21)
}
