plugins {
    id("com.diffplug.spotless") version "7.2.1"
}

// O formatador é resolvido uma vez, no projeto raiz (o projeto do mod usa repositórios próprios do Loom).
spotless {
    predeclareDeps()
}

configure<com.diffplug.gradle.spotless.SpotlessExtensionPredeclare> {
    java {
        googleJavaFormat()
    }
}

// Os módulos puros (sem Minecraft) seguem estas regras; o mod (mc-1.8.9) tem build próprio.
configure(subprojects.filter { !it.name.startsWith("mc-") }) {
    apply(plugin = "java-library")

    extensions.configure<JavaPluginExtension> {
        withSourcesJar()
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        // O common precisa rodar na 1.8.9 (Java 8), então compila para Java 8.
        options.release.set(8)
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options", "-Werror"))
    }

    dependencies {
        "testImplementation"(platform("org.junit:junit-bom:5.13.4"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
    }

}

subprojects {
    apply(plugin = "com.diffplug.spotless")
    extensions.configure<com.diffplug.gradle.spotless.SpotlessExtension> {
        java {
            target("src/**/*.java")
            targetExclude("**/DesignTokens.java")
            googleJavaFormat().aosp()
            removeUnusedImports()
        }
    }
}
