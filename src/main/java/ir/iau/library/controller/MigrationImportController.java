package ir.iau.library.controller;

import ir.iau.library.entity.MigrationImportJob;
import ir.iau.library.repository.MigrationImportJobRepository;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/migration-import")
@RequiredArgsConstructor
@Slf4j
public class MigrationImportController {
    private static final long MAX_FILE_BYTES = 2L * 1024 * 1024;
    private static final int MAX_LINES = 5000;
    private static final int MAX_REPORTED_ERRORS = 100;
    private static final Set<String> SOURCES = Set.of("CSV", "MARC", "KOHA", "EVERGREEN");

    private final MigrationImportJobRepository repo;

    @GetMapping
    @Transactional(readOnly = true)
    public List<MigrationImportJob> list() {
        return repo.findTop100ByOrderByCreatedAtDesc();
    }

    /**
     * A bounded, text-only structural preview. This does not import, transform,
     * map, or persist the uploaded file and must never be treated as a successful migration.
     */
    @PostMapping("/preview")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public MigrationImportJob preview(@RequestParam @NotBlank String source,
                                      @RequestPart("file") MultipartFile file,
                                      Authentication authentication) throws IOException {
        String normalizedSource = source.trim().toUpperCase(Locale.ROOT);
        if (!SOURCES.contains(normalizedSource)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Supported preview sources are CSV, MARC, KOHA and EVERGREEN. Use the dedicated Excel importer for XLSX.");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A non-empty migration file is required");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Migration preview files are limited to 2 MiB");
        }
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new org.springframework.security.access.AccessDeniedException("Authenticated actor is required");
        }

        String content;
        try {
            content = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(file.getBytes())).toString();
        } catch (CharacterCodingException e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "This preview accepts UTF-8 text files only. Binary workbooks require the Excel importer.");
        }

        int total = 0;
        int valid = 0;
        List<String> errors = new ArrayList<>();
        String[] lines = content.split("\\R", -1);
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            if (line.isBlank()) continue;
            total++;
            if (total > MAX_LINES) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                        "Migration preview is limited to 5000 non-empty lines");
            }
            if (isStructurallyRecognizable(normalizedSource, line)) {
                valid++;
            } else if (errors.size() < MAX_REPORTED_ERRORS) {
                errors.add("Line " + (index + 1) + ": unrecognized text structure");
            }
        }

        String safeName = safeFileName(file.getOriginalFilename());
        String report = "{\"mode\":\"STRUCTURAL_PREVIEW_ONLY\",\"reportedErrors\":"
                + errors.size() + ",\"errorsTruncated\":" + (total - valid > errors.size()) + "}";
        return repo.save(MigrationImportJob.builder()
                .source(normalizedSource)
                .status("PREVIEW_ONLY")
                .fileName(safeName)
                .totalRows(total)
                .validRows(valid)
                .errorRows(total - valid)
                .reportJson(report)
                .createdBy(authentication.getName())
                .createdAt(Instant.now())
                .build());
    }

    private static boolean isStructurallyRecognizable(String source, String line) {
        String value = line.stripLeading();
        return switch (source) {
            case "MARC" -> value.startsWith("=LDR") || value.startsWith("=001")
                    || value.matches("=[0-9A-Z]{3}.*");
            case "CSV" -> value.contains(",") || value.contains("\t");
            case "KOHA", "EVERGREEN" -> value.startsWith("<") || value.contains(",") || value.contains("\t")
                    || value.matches("=[0-9A-Z]{3}.*");
            default -> false;
        };
    }

    private static String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) return "migration.txt";
        String safe = java.nio.file.Paths.get(fileName).getFileName().toString()
                .replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.substring(0, Math.min(safe.length(), 255));
    }
}
