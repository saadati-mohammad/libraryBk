package ir.iau.library.controller;

import ir.iau.library.dto.BookDto;
import ir.iau.library.dto.WorkDto;
import ir.iau.library.service.EntityMapper;
import ir.iau.library.service.WorkService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/works")
public class WorkController {

    private static final Set<String> WORK_SORTABLE = Set.of(
            "id", "title", "normalizedTitle", "subject", "createdAt", "updatedAt");
    private static final Set<String> BOOK_SORTABLE = Set.of(
            "id", "title", "author", "translator", "publisher", "isbn10", "isbn13",
            "description", "deweyDecimal", "congressClassification", "subject", "summary",
            "publicationDate", "pageCount", "language", "edition", "copyCount",
            "librarySection", "shelfCode", "rowNumbers", "columnNumber", "positionNote",
            "active");

    @Autowired private WorkService workService;
    @Autowired private EntityMapper entityMapper;

    @GetMapping
    public Page<WorkDto> list(@RequestParam(required = false) String q,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "10") int size,
                              @RequestParam(defaultValue = "id,desc") String sort) {
        Pageable pageable = PageableFactory.of(page, size, sort, WORK_SORTABLE, Sort.Direction.DESC);
        return workService.list(q, pageable);
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkDto> get(@PathVariable Long id) {
        return ResponseEntity.ok(workService.get(id));
    }

    @PostMapping
    public ResponseEntity<WorkDto> create(@Valid @RequestBody WorkDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(workService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<WorkDto> update(@PathVariable Long id, @Valid @RequestBody WorkDto dto) {
        return ResponseEntity.ok(workService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        workService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Editions (Book records) belonging to this intellectual work. */
    @GetMapping("/{id}/editions")
    public Page<BookDto> editions(@PathVariable Long id,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "10") int size,
                                  @RequestParam(defaultValue = "id,desc") String sort) {
        Pageable pageable = PageableFactory.of(page, size, sort, BOOK_SORTABLE, Sort.Direction.ASC);
        return workService.editions(id, pageable).map(entityMapper::toDto);
    }

    /** Physical copies/items across all editions of this work. */
    @GetMapping("/{id}/items")
    public java.util.List<ir.iau.library.dto.BookItemDto> items(@PathVariable Long id) {
        return workService.items(id);
    }
}
