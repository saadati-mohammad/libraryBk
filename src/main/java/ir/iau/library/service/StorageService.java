
package ir.iau.library.service;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

public interface StorageService {
    String store(String folder, String filename, InputStream in, long size, String contentType) throws IOException;
    Optional<byte[]> read(String key) throws IOException;
    void delete(String key) throws IOException;
}
