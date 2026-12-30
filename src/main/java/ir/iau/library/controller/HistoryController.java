package ir.iau.library.controller;

import ir.iau.library.entity.Book;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Message;
import ir.iau.library.entity.Person;
import ir.iau.library.entity.Reservation;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HistoryController {
    private static final int MAX_REVISIONS = 100;
    private final EntityManager entityManager;

    @GetMapping("/{entity}/{id}")
    public List<Map<String, Object>> revisions(@PathVariable String entity, @PathVariable Long id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("A positive record id is required");
        Class<?> entityClass = switch (entity.toLowerCase()) {
            case "book" -> Book.class;
            case "person" -> Person.class;
            case "loan", "bookloan" -> BookLoan.class;
            case "reservation" -> Reservation.class;
            case "message" -> Message.class;
            default -> throw new IllegalArgumentException("Unsupported entity: " + entity);
        };
        AuditReader reader = AuditReaderFactory.get(entityManager);
        List<Number> allRevisions = reader.getRevisions(entityClass, id);
        int start = Math.max(0, allRevisions.size() - MAX_REVISIONS);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Number revision : allRevisions.subList(start, allRevisions.size())) {
            Object value = reader.find(entityClass, id, revision);
            if (value == null) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("revision", revision);
            row.put("entity", safeFields(value));
            result.add(row);
        }
        return result;
    }

    /**
     * Return an explicit allowlist only. Never serialize Envers entities directly:
     * they contain contact information, national IDs, notes, attachments and relations.
     */
    private static Map<String, Object> safeFields(Object value) {
        Map<String, Object> fields = new LinkedHashMap<>();
        if (value instanceof Book book) {
            fields.put("title", book.getTitle());
            fields.put("author", book.getAuthor());
            fields.put("isbn", book.getIsbn13() != null ? book.getIsbn13() : book.getIsbn10());
            fields.put("active", book.getActive());
        } else if (value instanceof Person person) {
            fields.put("active", person.getActive());
            fields.put("membershipType", person.getMembershipType());
        } else if (value instanceof BookLoan loan) {
            fields.put("status", loan.getStatus() == null ? null : loan.getStatus().name());
            fields.put("loanDate", loan.getLoanDate());
            fields.put("dueDate", loan.getDueDate());
            fields.put("returnDate", loan.getReturnDate());
        } else if (value instanceof Reservation reservation) {
            fields.put("status", reservation.getStatus() == null ? null : reservation.getStatus().name());
            fields.put("reservationDate", reservation.getReservationDate());
        } else if (value instanceof Message message) {
            fields.put("subject", message.getSubject());
            fields.put("messageStatus", message.getMessageStatus());
        }
        return fields;
    }
}
