package ir.iau.library.controller;

import ir.iau.library.dto.BookItemDto;
import ir.iau.library.entity.BookItemStatus;
import ir.iau.library.service.BookItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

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
    public ResponseEntity<BookItemDto> create(@RequestBody Map<String, Object> body) {
        Long bookId = body.get("bookId") == null ? null : ((Number) body.get("bookId")).longValue();
        String barcode = body.get("barcode") == null ? null : String.valueOf(body.get("barcode"));
        String locationCode = body.get("locationCode") == null ? null : String.valueOf(body.get("locationCode"));
        String conditionNote = body.get("conditionNote") == null ? null : String.valueOf(body.get("conditionNote"));
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(bookId, barcode, locationCode, conditionNote));
    }

    @PatchMapping("/{id}/status")
    public BookItemDto updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        BookItemStatus status = body.get("status") == null ? null : BookItemStatus.valueOf(String.valueOf(body.get("status")).trim().toUpperCase());
        String conditionNote = body.get("conditionNote") == null ? null : String.valueOf(body.get("conditionNote"));
        return service.updateStatus(id, status, conditionNote);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/book/{bookId}/reconcile")
    public List<BookItemDto> reconcile(@PathVariable Long bookId) {
        return service.reconcileForBook(bookId);
    }
}
