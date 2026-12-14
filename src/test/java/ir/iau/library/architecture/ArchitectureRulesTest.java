package ir.iau.library.architecture;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ArchitectureRulesTest {

    @Test
    void servicePackageExistsAndHasServices() throws IOException {
        Path root = Path.of("src/main/java/ir/iau/library/service");
        assertTrue(Files.exists(root));
        try (Stream<Path> paths = Files.walk(root)) {
            long count = paths.filter(p -> p.toString().endsWith("Service.java")).count();
            assertTrue(count > 0);
        }
    }

    @Test
    void controllersPackageExists() {
        assertTrue(Files.exists(Path.of("src/main/java/ir/iau/library/controller")));
    }
}
