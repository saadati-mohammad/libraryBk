package ir.iau.library.controller;

import ir.iau.library.dto.BookItemDto;
import ir.iau.library.dto.CreateBookItemRequest;
import ir.iau.library.dto.UpdateBookItemRequest;
import ir.iau.library.service.BookItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/book-items", "/api/items"})
@RequiredArgsConstructor
public class BookItemController {
    private final BookItemService service;

    @GetMapping("/book/{bookId}")
    public List<BookItemDto> listForBook(@PathVariable Long bookId) {
        return service.listForBook(bookId);
    }

    @GetMapping("/barcode/{barcode}")
    public BookItemDto getByBarcode(@PathVariable String barcode) {
        return service.getByBarcode(barcode);
    }

    @PostMapping
    public ResponseEntity<BookItemDto> create(@Valid @RequestBody CreateBookItemRequest request,
                                              Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(
                request.bookId(), request.barcode(), request.locationCode(),
                request.conditionNote(), authentication.getName()));
    }

    @PatchMapping("/{id}/status")
    public BookItemDto updateStatus(@PathVariable Long id,
                                    @Valid @RequestBody UpdateBookItemRequest request,
                                    Authentication authentication) {
        return service.updateStatus(id, request.status(), request.conditionNote(), authentication.getName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication) {
        service.delete(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/book/{bookId}/reconcile")
    public List<BookItemDto> reconcile(@PathVariable Long bookId, Authentication authentication) {
        return service.reconcileForBook(bookId, authentication.getName());
    }
}
