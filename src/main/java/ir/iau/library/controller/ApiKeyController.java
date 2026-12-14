
package ir.iau.library.controller;
import ir.iau.library.entity.ApiKey;
import ir.iau.library.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {
    private final ApiKeyRepository repo;

    @GetMapping
    public List<ApiKey> list() { return repo.findAll(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(@RequestBody Map<String,String> body) throws Exception {
        String name = body.getOrDefault("name","key");
        String raw = UUID.randomUUID().toString().replace("-","") + UUID.randomUUID().toString().replace("-","");
        String hash = hex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        ApiKey saved = repo.save(ApiKey.builder().name(name).keyHash(hash).scopes(body.getOrDefault("scopes","read")).active(true).createdAt(Instant.now()).build());
        return Map.of("id", saved.getId(), "name", saved.getName(), "apiKey", raw, "note", "Store this key now; only hash is persisted.");
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id){ repo.deleteById(id); }

    private static String hex(byte[] b){ StringBuilder sb=new StringBuilder(); for(byte x:b) sb.append(String.format("%02x",x)); return sb.toString(); }
}
