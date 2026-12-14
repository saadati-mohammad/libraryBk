
package ir.iau.library.controller;
import ir.iau.library.entity.CashDrawerSession;
import ir.iau.library.repository.CashDrawerSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/cash-fund")
@RequiredArgsConstructor
public class CashFundController {
    private final CashDrawerSessionRepository repo;

    @GetMapping
    public List<CashDrawerSession> list(){ return repo.findAll(); }

    @PostMapping("/open")
    @ResponseStatus(HttpStatus.CREATED)
    public CashDrawerSession open(@RequestBody Map<String,Object> body){
        return repo.save(CashDrawerSession.builder()
                .openedBy(String.valueOf(body.getOrDefault("openedBy","")))
                .openedAt(Instant.now())
                .openingAmount(body.get("openingAmount")==null?0:Integer.valueOf(String.valueOf(body.get("openingAmount"))))
                .note((String)body.get("note"))
                .build());
    }

    @PostMapping("/{id}/close")
    public CashDrawerSession close(@PathVariable Long id, @RequestBody Map<String,Object> body){
        CashDrawerSession s = repo.findById(id).orElseThrow();
        s.setClosedBy(String.valueOf(body.getOrDefault("closedBy","")));
        s.setClosedAt(Instant.now());
        s.setClosingAmount(body.get("closingAmount")==null?null:Integer.valueOf(String.valueOf(body.get("closingAmount"))));
        return repo.save(s);
    }
}
