
package ir.iau.library.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.file.*;
import java.util.Optional;

@Service
public class LocalStorageService implements StorageService {
    @Value("${app.upload.dir:${user.home}/chat-uploads}")
    private String root;

    private Path root() throws IOException { Path p = Path.of(root); Files.createDirectories(p); return p; }

    @Override
    public String store(String folder, String filename, InputStream in, long size, String contentType) throws IOException {
        Path dir = root().resolve(folder == null ? "" : folder).normalize();
        Files.createDirectories(dir);
        Path target = dir.resolve(Path.of(filename).getFileName().toString()).normalize();
        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        return root().relativize(target).toString().replace('\\','/');
    }
    @Override
    public Optional<byte[]> read(String key) throws IOException {
        Path p = root().resolve(key).normalize();
        if (!p.startsWith(root()) || !Files.exists(p)) return Optional.empty();
        return Optional.of(Files.readAllBytes(p));
    }
    @Override
    public void delete(String key) throws IOException {
        Path p = root().resolve(key).normalize();
        if (p.startsWith(root())) Files.deleteIfExists(p);
    }
}
