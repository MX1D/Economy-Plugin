plugins {
    java
    id("io.github.goooler.shadow") version "8.1.8"
    id("xyz.jpenilla.run-paper") version "2.3.0"
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.19" apply false
}

allprojects {
    group = "work.mxwilbur"
    version = "1.0-SNAPSHOT"

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

subprojects {
    apply(plugin = "java-library")

    java {
        toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    }

    tasks.withType<JavaCompile> {
        options.compilerArgs.add("-XDstringConcat=inline")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":nms-1_20_6"))
    implementation(project(":nms-1_21_11"))
}

tasks {
    shadowJar {
        destinationDirectory.set(file("/mnt/data/MC/Servers/1.21.11/plugins"))
        archiveClassifier.set("")
    }

    build {
        dependsOn(shadowJar)
    }
}