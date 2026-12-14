
package ir.iau.library.controller;
import ir.iau.library.entity.MigrationImportJob;
import ir.iau.library.repository.MigrationImportJobRepository;
import ir.iau.library.service.JobService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/migration-import")
@RequiredArgsConstructor
public class MigrationImportController {
    private final MigrationImportJobRepository repo;
    private final JobService jobService;

    @GetMapping
    public List<MigrationImportJob> list() { return repo.findAll(); }

    @PostMapping("/preview")
    @ResponseStatus(HttpStatus.CREATED)
    public MigrationImportJob preview(@RequestParam String source,
                                      @RequestParam(required=false) MultipartFile file) throws Exception {
        String name = file!=null ? file.getOriginalFilename() : "unknown";
        int total = 0;
        int valid = 0;
        List<String> errors = new ArrayList<>();
        if (file != null && !file.isEmpty()) {
            String content = new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8);
            String[] lines = content.split("\r?\n");
            for (String line : lines) {
                if (line.isBlank()) continue;
                total++;
                // Minimal validation: CSV/MARC line must have a separator or be non-trivial
                if (line.contains(",") || line.contains("\t") || line.startsWith("=") || source.equalsIgnoreCase("MARC")) valid++;
                else errors.add("Line " + total + ": unrecognized format");
            }
        }
        var job = jobService.create("IMPORT", "admin");
        jobService.done(job, "Preview completed");
        MigrationImportJob rec = MigrationImportJob.builder()
                .source(source.toUpperCase())
                .status(errors.isEmpty()?"VALIDATED":"PREVIEW")
                .fileName(name)
                .totalRows(total)
                .validRows(valid)
                .errorRows(errors.size())
                .reportJson("{\"errors\":" + errors.size() + "}")
                .createdBy("admin")
                .createdAt(Instant.now())
                .build();
        return repo.save(rec);
    }
}
