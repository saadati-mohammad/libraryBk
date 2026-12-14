
package ir.iau.library.controller;
import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import ir.iau.library.repository.BookItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/batch")
@RequiredArgsConstructor
public class BatchOpsController {
    private final BookItemRepository bookItemRepository;

    @PostMapping("/items/status")
    public Map<String,Object> updateStatus(@RequestBody Map<String,Object> body) {
        @SuppressWarnings("unchecked")
        List<Integer> ids = (List<Integer>) body.getOrDefault("ids", List.of());
        String status = String.valueOf(body.get("status"));
        int updated=0;
        for (Integer id : ids) {
            var item = bookItemRepository.findById(id.longValue()).orElse(null);
            if (item == null) continue;
            item.setStatus(BookItemStatus.valueOf(status));
            item.setUpdatedAt(Instant.now());
            bookItemRepository.save(item);
            updated++;
        }
        return Map.of("updated", updated);
    }

    @PostMapping("/items/location")
    public Map<String,Object> updateLocation(@RequestBody Map<String,Object> body) {
        @SuppressWarnings("unchecked")
        List<Integer> ids = (List<Integer>) body.getOrDefault("ids", List.of());
        String location = String.valueOf(body.get("locationCode"));
        int updated=0;
        for (Integer id : ids) {
            var item = bookItemRepository.findById(id.longValue()).orElse(null);
            if (item == null) continue;
            item.setLocationCode(location);
            item.setUpdatedAt(Instant.now());
            bookItemRepository.save(item);
            updated++;
        }
        return Map.of("updated", updated);
    }

    @PostMapping(value="/labels", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<byte[]> labels(@RequestBody Map<String,Object> body) {
        @SuppressWarnings("unchecked")
        List<Integer> ids = (List<Integer>) body.getOrDefault("ids", List.of());
        StringBuilder sb = new StringBuilder();
        sb.append("<!doctype html><html><head><meta charset='utf-8'><title>Labels</title>")
          .append("<style>.label{display:inline-block;border:1px solid #000;padding:8px;margin:6px;width:220px;font-family:monospace} .barcode{font-size:18px;letter-spacing:2px}</style></head><body>");
        for (Integer id : ids) {
            bookItemRepository.findById(id.longValue()).ifPresent(item -> {
                sb.append("<div class='label'><div>").append(escape(item.getBook()!=null?item.getBook().getTitle():"")).append("</div>")
                  .append("<div class='barcode'>").append(escape(item.getBarcode())).append("</div>")
                  .append("<div>").append(escape(item.getLocationCode()==null?"":item.getLocationCode())).append("</div></div>");
            });
        }
        sb.append("<script>window.print&&window.print()</script></body></html>");
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String escape(String s){ return s==null?"":s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
}
