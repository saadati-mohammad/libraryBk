
package ir.iau.library.controller;
import ir.iau.library.entity.ThesisRecord;
import ir.iau.library.repository.ThesisRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/theses")
@RequiredArgsConstructor
public class ThesisController {
    private final ThesisRecordRepository repo;
    @GetMapping public List<ThesisRecord> list(){ return repo.findAll(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ThesisRecord create(@RequestBody ThesisRecord t){ t.setId(null); return repo.save(t); }
}
