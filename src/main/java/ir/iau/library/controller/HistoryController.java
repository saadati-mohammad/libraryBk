
package ir.iau.library.controller;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HistoryController {
    private final EntityManager entityManager;

    @GetMapping("/{entity}/{id}")
    public List<Map<String, Object>> revisions(@PathVariable String entity, @PathVariable Long id) throws Exception {
        Class<?> clazz = switch (entity.toLowerCase()) {
            case "book" -> ir.iau.library.entity.Book.class;
            case "person" -> ir.iau.library.entity.Person.class;
            case "loan", "bookloan" -> ir.iau.library.entity.BookLoan.class;
            case "reservation" -> ir.iau.library.entity.Reservation.class;
            case "message" -> ir.iau.library.entity.Message.class;
            default -> throw new IllegalArgumentException("Unsupported entity: " + entity);
        };
        AuditReader reader = AuditReaderFactory.get(entityManager);
        List<Number> revs = reader.getRevisions(clazz, id);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Number rev : revs) {
            Object entityRev = reader.find(clazz, id, rev);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("revision", rev);
            row.put("entity", entityRev);
            out.add(row);
        }
        return out;
    }
}
