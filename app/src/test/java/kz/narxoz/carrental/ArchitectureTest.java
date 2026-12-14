package kz.narxoz.carrental;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static final Path MAIN = Path.of("src/main/java");

    private static List<Path> javaFiles(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void javaHasNoUrlLiteralsAndNoSecrets() throws IOException {
        List<String> forbidden = List.of("http://", "https://", "jdbc:postgresql", "{noop}", "dev-secret");
        for (Path file : javaFiles(MAIN)) {
            String text = Files.readString(file);
            for (String word : forbidden) {
                assertTrue(!text.contains(word), file + " must not contain: " + word);
            }
        }
    }

    @Test
    void noSecondCorrelationIdIsMintedInTheHandlerPackage() throws IOException {
        for (Path file : javaFiles(MAIN.resolve("kz/narxoz/carrental/handler"))) {
            if (file.getFileName().toString().equals("CorrelationFilter.java")) {
                continue;
            }
            assertTrue(!Files.readString(file).contains("UUID.randomUUID()"),
                    file + " mints an id: only CorrelationFilter may");
        }
    }

    @Test
    void domainIsNotImportedBackFromTheAppModule() throws IOException {
        assertTrue(!Files.exists(MAIN.resolve("kz/narxoz/carrental/domain")),
                "domain classes live in the domain module");
    }
}
