package ir.iau.library.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

@Service
public class LocalStorageService implements StorageService {
    @Value("${app.upload.dir:${user.home}/chat-uploads}")
    private String root;

    @Value("${app.upload.max-file-size:10485760}")
    private long maxFileSize;

    /**
     * Resolve the configured root once per operation. Returning the real path means
     * every subsequent containment check uses the canonical directory, not a
     * relative path or a symlink alias.
     */
    private Path root() throws IOException {
        if (root == null || root.isBlank()) {
            throw new IOException("Storage root is not configured");
        }
        Path configured = Path.of(root).toAbsolutePath().normalize();
        Files.createDirectories(configured);
        return configured.toRealPath();
    }

    @Override
    public String store(String folder, String filename, InputStream in, long size, String contentType)
            throws IOException {
        if (in == null) throw new IOException("Storage input stream is required");
        if (size < 0 || size > maxFileSize) {
            throw new IOException("File size is outside the configured limit");
        }

        Path base = root();
        Path relativeFolder = safeRelativePath(folder);
        Path requestedDirectory = base.resolve(relativeFolder).normalize();
        requireWithinRoot(base, requestedDirectory, "Storage folder escapes the configured root");
        rejectSymbolicLinkComponents(base, requestedDirectory);
        Files.createDirectories(requestedDirectory);
        // Re-check after creation to reject a concurrently introduced symlink.
        rejectSymbolicLinkComponents(base, requestedDirectory);

        Path directory = requestedDirectory.toRealPath();
        requireWithinRoot(base, directory, "Storage folder resolves outside the configured root");

        if (filename == null || filename.isBlank()) {
            throw new IOException("A storage filename is required");
        }
        final Path leaf;
        try {
            leaf = Path.of(filename).getFileName();
        } catch (InvalidPathException invalidPath) {
            throw new IOException("Invalid storage filename", invalidPath);
        }
        if (leaf == null || leaf.toString().isBlank()
                || ".".equals(leaf.toString()) || "..".equals(leaf.toString())) {
            throw new IOException("Invalid storage filename");
        }

        Path target = directory.resolve(leaf.toString()).normalize();
        requireWithinRoot(base, target, "Storage target escapes the configured root");

        // CREATE_NEW + NOFOLLOW_LINKS prevents a pre-existing symbolic link or a
        // colliding filename from redirecting a write to an unrelated file.
        boolean completed = false;
        long copied = 0;
        try (OutputStream output = Files.newOutputStream(target,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                copied += read;
                if (copied > maxFileSize) {
                    throw new IOException("File content exceeds the configured size limit");
                }
                output.write(buffer, 0, read);
            }
            if (copied != size) {
                throw new IOException("Declared file size does not match the stored content");
            }
            completed = true;
        } finally {
            if (!completed) Files.deleteIfExists(target);
        }

        return base.relativize(target).toString().replace('\\', '/');
    }

    @Override
    public Optional<byte[]> read(String key) throws IOException {
        Path file = resolveExistingFile(key);
        if (file == null || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            return Optional.empty();
        }
        return Optional.of(Files.readAllBytes(file));
    }

    @Override
    public void delete(String key) throws IOException {
        Path file = resolveExistingFile(key);
        if (file != null && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(file);
        }
    }

    private Path resolveExistingFile(String key) throws IOException {
        if (key == null || key.isBlank()) return null;

        final Path relative;
        try {
            relative = Path.of(key);
        } catch (InvalidPathException invalidPath) {
            return null;
        }
        if (relative.isAbsolute()) return null;

        Path base = root();
        Path candidate = base.resolve(relative).normalize();
        if (!candidate.startsWith(base) || Files.isSymbolicLink(candidate)
                || !Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
            return null;
        }

        Path realFile = candidate.toRealPath();
        return realFile.startsWith(base) ? realFile : null;
    }

    private static Path safeRelativePath(String value) throws IOException {
        if (value == null || value.isBlank()) return Path.of("");
        try {
            Path relative = Path.of(value).normalize();
            if (relative.isAbsolute() || relative.startsWith("..")) {
                throw new IOException("Storage folder must be a relative path inside the configured root");
            }
            return relative;
        } catch (InvalidPathException invalidPath) {
            throw new IOException("Invalid storage folder", invalidPath);
        }
    }

    private static void rejectSymbolicLinkComponents(Path root, Path candidate) throws IOException {
        Path current = root;
        for (Path component : root.relativize(candidate)) {
            current = current.resolve(component);
            if (Files.isSymbolicLink(current)) {
                throw new IOException("Storage path must not contain symbolic links");
            }
        }
    }

    private static void requireWithinRoot(Path root, Path candidate, String message) throws IOException {
        if (!candidate.startsWith(root)) throw new IOException(message);
    }
}
