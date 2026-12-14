
package ir.iau.library.controller;
import ir.iau.library.entity.AcquisitionRequest;
import ir.iau.library.repository.AcquisitionRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/admin/acquisitions")
@RequiredArgsConstructor
public class AcquisitionController {
    private final AcquisitionRequestRepository repo;
    @GetMapping public List<AcquisitionRequest> list(){ return repo.findAll(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public AcquisitionRequest create(@RequestBody AcquisitionRequest r){ r.setId(null); r.setCreatedAt(Instant.now()); if(r.getStatus()==null) r.setStatus("REQUESTED"); return repo.save(r); }
}
