package ir.iau.library.controller;

import ir.iau.library.dto.ApiKeyDto;
import ir.iau.library.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {
    private final ApiKeyRepository repo;

    @GetMapping
    public List<ApiKeyDto> list() {
        return repo.findAll().stream().map(ApiKeyDto::from).toList();
    }

    /**
     * API-key records are not currently connected to an authentication filter or scoped
     * authorization model. Creating a key here would produce a credential that grants no
     * defined capability, so fail closed rather than pretending key management is operational.
     */
    @PostMapping
    public ResponseEntity<Map<String, String>> create() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "API_KEY_AUTHENTICATION_NOT_IMPLEMENTED",
                "message", "API keys cannot be issued until authentication, scopes, rotation and revocation enforcement are implemented."));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!repo.existsById(id)) {
            throw new jakarta.persistence.EntityNotFoundException("API key not found");
        }
        repo.deleteById(id);
    }
}
