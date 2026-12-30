package ir.iau.library.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class LocalStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    private Path root;
    private LocalStorageService storage;

    @BeforeEach
    void setUp() {
        root = temporaryDirectory.resolve("storage");
        storage = new LocalStorageService();
        ReflectionTestUtils.setField(storage, "root", root.toString());
        ReflectionTestUtils.setField(storage, "maxFileSize", 1024L);
    }

    @Test
    void storesReadsAndDeletesAFileInsideTheConfiguredRoot() throws Exception {
        byte[] content = "safe attachment".getBytes(StandardCharsets.UTF_8);

        String key = storage.store("messages/42", "note.txt",
                new ByteArrayInputStream(content), content.length, "text/plain");

        assertThat(key).isEqualTo("messages/42/note.txt");
        assertThat(storage.read(key)).isPresent();
        assertThat(storage.read(key).orElseThrow()).containsExactly(content);
        storage.delete(key);
        assertThat(storage.read(key)).isEmpty();
    }

    @Test
    void rejectsAbsoluteAndParentTraversalFoldersBeforeWriting() {
        byte[] content = "outside".getBytes(StandardCharsets.UTF_8);
        Path outside = temporaryDirectory.resolve("outside.txt");

        assertThatThrownBy(() -> storage.store("../../", "outside.txt",
                new ByteArrayInputStream(content), content.length, "text/plain"))
                .isInstanceOf(IOException.class);
        assertThat(Files.exists(outside)).isFalse();

        assertThatThrownBy(() -> storage.store(outside.getParent().toString(), "outside.txt",
                new ByteArrayInputStream(content), content.length, "text/plain"))
                .isInstanceOf(IOException.class);
        assertThat(Files.exists(outside)).isFalse();
    }

    @Test
    void readAndDeleteIgnoreTraversalKeys() throws Exception {
        Path outside = temporaryDirectory.resolve("secret.txt");
        Files.writeString(outside, "do not touch");

        assertThat(storage.read("../secret.txt")).isEmpty();
        storage.delete("../secret.txt");

        assertThat(Files.readString(outside)).isEqualTo("do not touch");
    }

    @Test
    void doesNotAllowAStoredFileToBeOverwrittenThroughASymlink() throws Exception {
        Path outside = temporaryDirectory.resolve("outside.txt");
        Files.writeString(outside, "original");

        createSymlinkOrSkip(root.resolve("alias.txt"), outside);

        byte[] replacement = "replacement".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> storage.store(null, "alias.txt",
                new ByteArrayInputStream(replacement), replacement.length, "text/plain"))
                .isInstanceOf(IOException.class);
        assertThat(Files.readString(outside)).isEqualTo("original");
    }

    @Test
    void rejectsDirectorySymlinksThatPointOutsideTheRoot() throws Exception {
        Path outside = temporaryDirectory.resolve("outside");
        Files.createDirectories(outside);
        Path secret = outside.resolve("secret.txt");
        Files.writeString(secret, "private");

        createSymlinkOrSkip(root.resolve("escape"), outside);

        assertThat(storage.read("escape/secret.txt")).isEmpty();
        storage.delete("escape/secret.txt");
        assertThat(Files.readString(secret)).isEqualTo("private");

        byte[] content = "cannot escape".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> storage.store("escape", "new.txt",
                new ByteArrayInputStream(content), content.length, "text/plain"))
                .isInstanceOf(IOException.class);
        assertThat(Files.exists(outside.resolve("new.txt"))).isFalse();
        assertThat(Files.exists(outside.resolve("new"))).isFalse();
        assertThatThrownBy(() -> storage.store("escape/new", "nested.txt",
                new ByteArrayInputStream(content), content.length, "text/plain"))
                .isInstanceOf(IOException.class);
        assertThat(Files.exists(outside.resolve("new"))).isFalse();
    }

    @Test
    void rejectsDeclaredSizesAboveLimitAndMismatchedStreamSizes() {
        byte[] content = "more than limit".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> storage.store(null, "large.txt",
                new ByteArrayInputStream(content), 2048, "text/plain"))
                .isInstanceOf(IOException.class);

        assertThatThrownBy(() -> storage.store(null, "mismatch.txt",
                new ByteArrayInputStream(content), content.length + 1, "text/plain"))
                .isInstanceOf(IOException.class);
        assertThat(Files.exists(root.resolve("mismatch.txt"))).isFalse();
    }

    private static void createSymlinkOrSkip(Path link, Path target) throws IOException {
        try {
            Files.createDirectories(link.getParent());
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | SecurityException | IOException unavailable) {
            assumeTrue(false, "Symbolic links are unavailable on this test platform");
        }
    }
}
