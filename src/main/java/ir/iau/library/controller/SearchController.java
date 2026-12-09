package ir.iau.library.controller;

import ir.iau.library.dto.BookDto;
import ir.iau.library.dto.BookFilterDto;
import ir.iau.library.dto.PersonFilterDto;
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

import java.util.LinkedHashMap;
import java.util.Map;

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
        BookFilterDto bookFilter = new BookFilterDto();
        bookFilter.setTitle(query);
        Page<BookDto> books = entityMapper.toBookDtoPage(bookService.findAllFiltered(bookFilter, PageRequest.of(0, limit)));

        PersonFilterDto personFilter = new PersonFilterDto();
        personFilter.setLastName(query);
        var people = personService.findAllFiltered(personFilter, PageRequest.of(0, limit));
        out.put("books", books.getContent());
        out.put("people", people.getContent());
        return out;
    }
}
