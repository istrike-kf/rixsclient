// Usamos primeiro o espelho oficial do Maven Central mantido pelo Google (mesmo conteúdo do Central,
// mais estável atrás de proxies). O Central fica como reserva.
pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "CentralMirror" }
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.legacyfabric.net/") { name = "LegacyFabric" }
    }
}

rootProject.name = "rixs-client"

dependencyResolutionManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "CentralMirror" }
        mavenCentral()
    }
}

// Módulos sem referências ao Minecraft.
include("common", "render-api")

// Adaptador para o Minecraft 1.8.9 (Legacy Fabric + Mixin). É o mod "rixsclient".
include("mc-1.8.9")
project(":mc-1.8.9").projectDir = file("versions/1.8.9")
