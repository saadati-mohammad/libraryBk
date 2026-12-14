
package ir.iau.library.controller;
import ir.iau.library.entity.ConsentRecord;
import ir.iau.library.repository.ConsentRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/public/consent")
@RequiredArgsConstructor
public class ConsentController {
    private final ConsentRecordRepository repo;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> accept(@RequestBody Map<String,String> body, HttpServletRequest req) {
        ConsentRecord r = ConsentRecord.builder()
                .email(body.get("email"))
                .consentType(body.getOrDefault("consentType","TERMS"))
                .version(body.getOrDefault("version","1"))
                .acceptedAt(Instant.now())
                .ipAddress(req.getRemoteAddr())
                .build();
        repo.save(r);
        return Map.of("status","accepted");
    }
}
