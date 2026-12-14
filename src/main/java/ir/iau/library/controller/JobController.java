
package ir.iau.library.controller;
import ir.iau.library.entity.JobRecord;
import ir.iau.library.repository.JobRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/jobs")
@RequiredArgsConstructor
public class JobController {
    private final JobRecordRepository repo;
    @GetMapping
    public List<JobRecord> list() { return repo.findTop100ByOrderByCreatedAtDesc(); }
    @GetMapping("/{id}")
    public JobRecord get(@PathVariable Long id) { return repo.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Job not found")); }
}
