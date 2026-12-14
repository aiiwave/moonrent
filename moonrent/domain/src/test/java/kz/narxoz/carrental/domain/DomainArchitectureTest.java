package kz.narxoz.carrental.domain;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DomainArchitectureTest {

    private static final Path DOMAIN = Path.of("src/main/java/kz/narxoz/carrental/domain");

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> files = Files.walk(DOMAIN)) {
            return files.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    @Test
    void domainHasNoFrameworkImports() throws IOException {
        List<String> forbidden = List.of("org.springframework", "java.sql", "java.net.http", "jakarta.",
                "ResponseEntity", "org.slf4j");
        for (Path file : javaFiles()) {
            String text = Files.readString(file);
            for (String word : forbidden) {
                assertTrue(!text.contains(word), file + " must not contain: " + word);
            }
        }
    }

    @Test
    void statusIsSealedAndRulesAreNotBeans() throws IOException {
        String status = Files.readString(DOMAIN.resolve("RentalStatus.java"));
        assertTrue(status.contains("sealed interface RentalStatus"));
        for (Path file : javaFiles()) {
            String text = Files.readString(file);
            assertTrue(!text.contains("@Service") && !text.contains("@Component"),
                    file + " must not be a Spring bean");
        }
    }
}
