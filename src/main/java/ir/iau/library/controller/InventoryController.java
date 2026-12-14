
package ir.iau.library.controller;
import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventorySessionRepository sessionRepo;
    private final InventoryScanRepository scanRepo;
    private final BookItemRepository bookItemRepository;

    @GetMapping("/sessions")
    public List<InventorySession> sessions() { return sessionRepo.findAll(); }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public InventorySession create(@RequestBody Map<String,String> body) {
        return sessionRepo.save(InventorySession.builder()
                .name(body.getOrDefault("name","Inventory"))
                .locationCode(body.get("locationCode"))
                .status("OPEN")
                .createdBy(body.get("createdBy"))
                .createdAt(Instant.now()).build());
    }

    @PostMapping("/sessions/{id}/scan")
    public Map<String,Object> scan(@PathVariable Long id, @RequestBody Map<String,String> body) {
        InventorySession s = sessionRepo.findById(id).orElseThrow();
        if (!"OPEN".equals(s.getStatus())) throw new IllegalStateException("Session is closed");
        String barcode = body.get("barcode");
        var itemOpt = bookItemRepository.findByBarcode(barcode);
        InventoryScan scan = scanRepo.save(InventoryScan.builder()
                .session(s).barcode(barcode).bookItemId(itemOpt.map(BookItem::getId).orElse(null))
                .scannedAt(Instant.now()).scannedBy(body.get("scannedBy")).build());
        return Map.of("scanId", scan.getId(), "found", itemOpt.isPresent());
    }

    @PostMapping("/sessions/{id}/close")
    public InventorySession close(@PathVariable Long id) {
        InventorySession s = sessionRepo.findById(id).orElseThrow();
        s.setStatus("CLOSED"); s.setClosedAt(Instant.now());
        return sessionRepo.save(s);
    }

    @GetMapping("/sessions/{id}/report")
    public Map<String,Object> report(@PathVariable Long id) {
        InventorySession s = sessionRepo.findById(id).orElseThrow();
        List<InventoryScan> scans = scanRepo.findBySessionId(id);
        long found = scans.stream().filter(x -> x.getBookItemId()!=null).count();
        long unknown = scans.size() - found;
        return Map.of("session", s, "totalScans", scans.size(), "foundItems", found, "unknownBarcodes", unknown, "scans", scans);
    }
}
