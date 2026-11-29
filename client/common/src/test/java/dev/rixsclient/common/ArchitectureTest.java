package dev.rixsclient.common;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Garante a regra da seção 1.4: o módulo common não conhece o Minecraft. */
class ArchitectureTest {
    @Test
    void commonNeverImportsMinecraft() throws IOException {
        Path sources = Paths.get("src/main/java");
        List<Path> offenders;
        try (Stream<Path> files = Files.walk(sources)) {
            offenders =
                    files.filter(p -> p.toString().endsWith(".java"))
                            .filter(ArchitectureTest::mentionsMinecraft)
                            .collect(Collectors.toList());
        }
        assertTrue(offenders.isEmpty(), "common não pode usar net.minecraft: " + offenders);
    }

    private static boolean mentionsMinecraft(Path file) {
        try {
            String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            return source.contains("net.minecraft") || source.contains("com.mojang");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
