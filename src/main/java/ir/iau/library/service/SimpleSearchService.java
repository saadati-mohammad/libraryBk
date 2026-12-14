package ir.iau.library.service;

import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.repository.BookLoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SimpleSearchService implements SearchService {
    private final BookRepository bookRepository;
    private final PersonRepository personRepository;
    private final BookLoanRepository loanRepository;

    @Override
    public Map<String, Object> search(String q, int page, int size) {
        String term = q == null ? "" : q.trim().toLowerCase();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("query", q);
        out.put("books", bookRepository.findAll().stream().filter(b -> contains(b.getTitle(),term) || contains(b.getAuthor(),term) || contains(b.getIsbn13(),term) || contains(b.getIsbn10(),term)).limit(size).toList());
        out.put("persons", personRepository.findAll().stream().filter(p -> contains(p.getFirstName(),term) || contains(p.getLastName(),term) || contains(p.getEmail(),term) || contains(p.getNationalId(),term)).limit(size).toList());
        return out;
    }

    @Override
    public List<String> suggest(String q, int limit) {
        String term = q == null ? "" : q.trim().toLowerCase();
        if (term.isEmpty()) return List.of();
        return bookRepository.findAll().stream().map(b -> b.getTitle()).filter(t -> t!=null && t.toLowerCase().contains(term)).distinct().limit(limit).toList();
    }

    private boolean contains(String v, String term) { return v != null && v.toLowerCase().contains(term); }
}
