// Usamos primeiro o espelho oficial do Maven Central mantido pelo Google (mesmo conteúdo do Central,
// mais estável atrás de proxies). O Central fica como reserva.
pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "CentralMirror" }
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
    }
}

rootProject.name = "rixs-client"

dependencyResolutionManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "CentralMirror" }
        mavenCentral()
    }
}

// Módulos sem referências ao Minecraft. As pastas de versão (versions/1.8.9, versions/1.21.x...)
// entram na Fase 5, cada uma com seu adaptador.
include("common", "render-api")
