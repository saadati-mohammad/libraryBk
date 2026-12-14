
package ir.iau.library.controller;
import ir.iau.library.entity.SerialIssue;
import ir.iau.library.repository.SerialIssueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/serials")
@RequiredArgsConstructor
public class SerialController {
    private final SerialIssueRepository repo;
    @GetMapping public List<SerialIssue> list(){ return repo.findAll(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public SerialIssue create(@RequestBody SerialIssue s){ s.setId(null); if(s.getStatus()==null) s.setStatus("EXPECTED"); return repo.save(s); }
}
