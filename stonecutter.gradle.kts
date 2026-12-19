plugins {
    id("dev.kikugie.stonecutter")
    // 26.x ships unobfuscated (no remapping); older versions need the remapping variant with Mojang mappings.
    id("net.fabricmc.fabric-loom") version "1.20.1" apply false
    id("net.fabricmc.fabric-loom-remap") version "1.20.1" apply false
}

stonecutter active "26.4.1"
