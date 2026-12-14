
package ir.iau.library.service;
import ir.iau.library.entity.JobRecord;
import ir.iau.library.repository.JobRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.Instant;

@Service @RequiredArgsConstructor
public class JobService {
    private final JobRecordRepository repo;
    public JobRecord create(String type, String createdBy) {
        return repo.save(JobRecord.builder().type(type).status("PENDING").progressPercent(0).createdBy(createdBy).createdAt(Instant.now()).build());
    }
    public JobRecord markRunning(JobRecord j) { j.setStatus("RUNNING"); j.setStartedAt(Instant.now()); j.setProgressPercent(0); return repo.save(j); }
    public JobRecord progress(JobRecord j, int pct, String msg) { j.setProgressPercent(pct); j.setMessage(msg); return repo.save(j); }
    public JobRecord done(JobRecord j, String msg) { j.setStatus("DONE"); j.setProgressPercent(100); j.setMessage(msg); j.setFinishedAt(Instant.now()); return repo.save(j); }
    public JobRecord failed(JobRecord j, String msg) { j.setStatus("FAILED"); j.setMessage(msg); j.setFinishedAt(Instant.now()); return repo.save(j); }
}
