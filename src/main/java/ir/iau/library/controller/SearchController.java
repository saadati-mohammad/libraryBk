package ir.iau.library.controller;

import ir.iau.library.dto.BookDto;
import ir.iau.library.dto.BookFilterDto;
import ir.iau.library.dto.PersonFilterDto;
import ir.iau.library.entity.Person;
import ir.iau.library.service.BookService;
import ir.iau.library.service.EntityMapper;
import ir.iau.library.service.PersonService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
public class SearchController {
    private final BookService bookService;
    private final PersonService personService;
    private final EntityMapper entityMapper;

    @GetMapping
    public Map<String, Object> search(@RequestParam(name = "q", defaultValue = "") String q,
                                      @RequestParam(defaultValue = "5") int size) {
        int limit = Math.min(Math.max(size, 1), 20);
        String query = q == null ? "" : q.trim();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("query", query);
        if (query.isEmpty()) {
            out.put("books", java.util.List.of());
            out.put("people", java.util.List.of());
            return out;
        }

        // Books: try title/author/isbn/subject and merge unique results.
        LinkedHashMap<Long, BookDto> booksById = new LinkedHashMap<>();
        for (String field : List.of("title", "author", "isbn", "subject")) {
            BookFilterDto f = new BookFilterDto();
            switch (field) {
                case "title" -> f.setTitle(query);
                case "author" -> f.setAuthor(query);
                case "isbn" -> { f.setIsbn10(query); f.setIsbn13(query); }
                case "subject" -> f.setSubject(query);
                default -> { }
            }
            try {
                Page<BookDto> page = entityMapper.toBookDtoPage(bookService.findAllFiltered(f, PageRequest.of(0, limit)));
                for (BookDto b : page.getContent()) {
                    if (b.getId() != null) booksById.putIfAbsent(b.getId(), b);
                }
            } catch (Exception ignored) {
                // Best-effort: one field's parse/validation issue should not break whole search.
            }
            if (booksById.size() >= limit) break;
        }

        // People: try lastName/firstName/nationalId/email.
        LinkedHashMap<Long, Person> peopleById = new LinkedHashMap<>();
        for (String field : List.of("lastName", "firstName", "nationalId", "email")) {
            PersonFilterDto f = new PersonFilterDto();
            switch (field) {
                case "lastName" -> f.setLastName(query);
                case "firstName" -> f.setFirstName(query);
                case "nationalId" -> f.setNationalId(query);
                case "email" -> f.setEmail(query);
                default -> { }
            }
            try {
                Page<Person> page = personService.findAllFiltered(f, PageRequest.of(0, limit));
                for (Person p : page.getContent()) {
                    if (p.getId() != null) peopleById.putIfAbsent(p.getId(), p);
                }
            } catch (Exception ignored) {
            }
            if (peopleById.size() >= limit) break;
        }

        out.put("books", booksById.values().stream().limit(limit).toList());
        out.put("people", peopleById.values().stream().limit(limit).toList());
        return out;
    }
}
