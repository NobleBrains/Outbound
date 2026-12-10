import net.fabricmc.loom.api.LoomGradleExtensionAPI

// This script runs once per Minecraft version (see settings.gradle.kts).
val mcVersion = stonecutter.current.version
// Minecraft is unobfuscated from 26.1 on. Older versions are remapped from Mojang mappings.
val obfuscated = stonecutter.eval(mcVersion, "<26.1")
val javaVersion = (findProperty("java.version") as String?)?.toInt() ?: if (obfuscated) 21 else 25

apply(plugin = if (obfuscated) "net.fabricmc.fabric-loom-remap" else "net.fabricmc.fabric-loom")
apply(plugin = "maven-publish")

val loom = extensions.getByType<LoomGradleExtensionAPI>()

version = "${property("mod.version")}+$mcVersion"
group = property("mod.group") as String

extensions.configure<BasePluginExtension> {
    archivesName = property("mod.id") as String
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") { name = "Fabric" }
}

// Remapping Loom uses mod* configurations, the unobfuscated one plain ones.
fun mod(configuration: String) = if (obfuscated) "mod" + configuration.replaceFirstChar(Char::uppercase) else configuration

dependencies {
    "minecraft"("com.mojang:minecraft:$mcVersion")
    if (obfuscated) {
        "mappings"(loom.officialMojangMappings())
    }
    mod("implementation")("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    mod("implementation")("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    "testImplementation"("org.junit.jupiter:junit-jupiter:5.10.2")
    "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
}

extensions.configure<JavaPluginExtension> {
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)
}

tasks {
    withType<JavaCompile>().configureEach {
        options.release = javaVersion
    }

    named<Test>("test") {
        useJUnitPlatform()
    }

    named<ProcessResources>("processResources") {
        val props = mapOf(
            "version" to project.version,
            "minecraft" to project.property("mod.mc_dep"),
            "loader" to project.property("deps.fabric_loader"),
            "java" to javaVersion,
        )
        inputs.properties(props)
        filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(props) }
    }

    // Copies this version's finished jar to <root>/build/libs, so all versions end up in one place.
    register<Copy>("buildAndCollect") {
        group = "build"
        from(named<AbstractArchiveTask>(if (obfuscated) "remapJar" else "jar").flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs"))
        dependsOn("build")
    }
}
