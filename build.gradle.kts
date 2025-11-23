plugins {
    kotlin("jvm") version "+"
    application
}

group = "br.com.dhionata"
version = "1.5.9"

application {
    mainClass.set("MainKt")
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(kotlin("stdlib"))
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

kotlin {
    jvmToolchain(21)
}
