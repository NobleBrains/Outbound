pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
}

stonecutter {
    create(rootProject) {
        // Every supported Minecraft version. Per-version dependencies live in versions/<version>/gradle.properties.
        versions("26.3", "26.4.1")
        // The version the sources in git are written for. Switch back to it before committing.
        vcsVersion = "26.4.1"
    }
}

rootProject.name = "outbound"
