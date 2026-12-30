package ir.iau.library.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.iau.library.dto.BookImportResult;
import ir.iau.library.dto.CommitImportPreviewRequest;
import ir.iau.library.dto.PersonImportResult;
import ir.iau.library.entity.ExcelImportPreview;
import ir.iau.library.repository.ExcelImportPreviewRepository;
import ir.iau.library.service.ExcelImportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/excel-import")
@RequiredArgsConstructor
@Slf4j
public class ExcelImportController {
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(15);
    private static final int MAX_ACTIVE_PREVIEWS_PER_OWNER = 5;
    private static final long MAX_EXCEL_BYTES = 10L * 1024 * 1024;
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ExcelImportService excelImportService;
    private final ExcelImportPreviewRepository previewRepository;
    private final ObjectMapper objectMapper;

    @PostMapping("/books/preview")
    @Transactional
    public ResponseEntity<Map<String, Object>> previewBooks(@RequestPart("file") MultipartFile file,
                                                             Authentication authentication) throws IOException {
        validateExcelUpload(file);
        BookImportResult result = excelImportService.previewBooksFromExcel(file);
        Map<String, Object> response = bookResult(result, true);
        response.put("preview", true);
        response.put("previewToken", createPreview("BOOKS", file, authentication.getName()));
        response.put("expiresAt", Instant.now().plus(PREVIEW_TTL).toString());
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/books", "/books/commit"})
    @Transactional
    public ResponseEntity<Map<String, Object>> commitBooks(
            @Valid @RequestBody CommitImportPreviewRequest request, Authentication authentication) {
        return ResponseEntity.ok(commitPreview(request.previewToken(), "BOOKS", authentication.getName()));
    }

    @PostMapping("/persons/preview")
    @Transactional
    public ResponseEntity<Map<String, Object>> previewPersons(@RequestPart("file") MultipartFile file,
                                                               Authentication authentication) throws IOException {
        validateExcelUpload(file);
        PersonImportResult result = excelImportService.previewPersonsFromExcel(file);
        Map<String, Object> response = personResult(result, true);
        response.put("preview", true);
        response.put("previewToken", createPreview("PERSONS", file, authentication.getName()));
        response.put("expiresAt", Instant.now().plus(PREVIEW_TTL).toString());
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/persons", "/persons/commit"})
    @Transactional
    public ResponseEntity<Map<String, Object>> commitPersons(
            @Valid @RequestBody CommitImportPreviewRequest request, Authentication authentication) {
        return ResponseEntity.ok(commitPreview(request.previewToken(), "PERSONS", authentication.getName()));
    }

    private static void validateExcelUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An Excel file is required");
        }
        if (file.getSize() > MAX_EXCEL_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Excel files are limited to 10 MiB");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx")) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Only .xlsx files are supported");
        }
    }

    private String createPreview(String type, MultipartFile file, String owner) throws IOException {
        Instant now = Instant.now();
        previewRepository.deleteExpired(now);
        long activePreviews = previewRepository.countByCreatedByAndStatusAndExpiresAtAfter(
                owner, "PREVIEWED", now);
        if (activePreviews >= MAX_ACTIVE_PREVIEWS_PER_OWNER) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many active previews. Commit or wait for an existing preview to expire.");
        }
        byte[] content = file.getBytes();
        ExcelImportPreview preview = ExcelImportPreview.builder()
                .previewToken(UUID.randomUUID().toString())
                .importType(type)
                .fileName(safeFileName(file.getOriginalFilename()))
                .fileSha256(sha256(content))
                .fileContent(content)
                .status("PREVIEWED")
                .createdBy(owner)
                .createdAt(now)
                .expiresAt(now.plus(PREVIEW_TTL))
                .build();
        previewRepository.save(preview);
        return preview.getPreviewToken();
    }

    private Map<String, Object> commitPreview(String token, String expectedType, String owner) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A preview token is required");
        }
        ExcelImportPreview preview = previewRepository.findForOwnerForUpdate(token.trim(), owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Import preview not found for the authenticated account"));

        if (!expectedType.equals(preview.getImportType())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Preview token belongs to another import type");
        }
        if ("COMMITTED".equals(preview.getStatus())) {
            return readResult(preview.getResultJson());
        }
        if (!"PREVIEWED".equals(preview.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Import preview is not available for commit");
        }
        if (preview.getExpiresAt() == null || !preview.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Import preview expired; upload the file again");
        }
        if (!sha256(preview.getFileContent()).equals(preview.getFileSha256())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Stored preview file failed integrity validation");
        }

        try {
            StoredMultipartFile file = new StoredMultipartFile(preview.getFileName(), preview.getFileContent());
            Map<String, Object> result;
            if ("BOOKS".equals(expectedType)) {
                result = bookResult(excelImportService.importBooksFromExcel(file), false);
            } else {
                result = personResult(excelImportService.importPersonsFromExcel(file), false);
            }
            result.put("success", true);
            result.put("preview", false);
            result.put("fileSha256", preview.getFileSha256());
            String resultJson = objectMapper.writeValueAsString(result);
            preview.setStatus("COMMITTED");
            preview.setCommittedAt(Instant.now());
            // Preserve a bounded replay window for clients that lost the commit response.
            preview.setExpiresAt(Instant.now().plus(Duration.ofHours(24)));
            preview.setResultJson(resultJson);
            preview.setFileContent(new byte[0]);
            previewRepository.save(preview);
            return result;
        } catch (IOException e) {
            log.error("Import preview commit failed (tokenId={}): {}", preview.getId(), e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "The stored import file could not be processed");
        }
    }

    private Map<String, Object> readResult(String json) {
        if (json == null || json.isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Committed import has no stored result");
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Committed import result cannot be replayed", e);
        }
    }

    private static Map<String, Object> bookResult(BookImportResult result, boolean preview) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("imported", preview ? 0 : result.imported());
        response.put("eligible", result.eligible());
        response.put("totalRows", result.totalRows());
        response.put("skippedDuplicates", result.skippedDuplicates());
        response.put("duplicateRows", result.duplicateRows());
        response.put("skippedInvalid", result.skippedInvalid());
        response.put("invalidRows", result.invalidRows());
        response.put("message", preview ? "Preview is ready; no data has been changed."
                : "Books imported; duplicate and invalid rows were skipped without overwriting existing records.");
        return response;
    }

    private static Map<String, Object> personResult(PersonImportResult result, boolean preview) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("imported", preview ? 0 : result.imported());
        response.put("eligible", result.eligible());
        response.put("totalRows", result.totalRows());
        response.put("skippedDuplicates", result.skippedDuplicates());
        response.put("duplicateRows", result.duplicateRows());
        response.put("skippedInvalid", result.skippedInvalid());
        response.put("invalidRows", result.invalidRows());
        response.put("message", preview ? "Preview is ready; no data has been changed."
                : "Persons imported; duplicate and invalid rows were skipped.");
        return response;
    }

    @ExceptionHandler(IOException.class)
    public ResponseEntity<Map<String, String>> unreadableWorkbook(IOException exception) {
        log.warn("Excel workbook could not be read: {}", exception.getMessage());
        return ResponseEntity.badRequest().body(Map.of("message", "فایل اکسل قابل خواندن نیست یا ساختار آن معتبر نیست."));
    }

    private static String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) return "upload.xlsx";
        String base = new File(fileName).getName().replaceAll("[^A-Za-z0-9._-]", "_");
        return base.substring(0, Math.min(base.length(), 255));
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static final class StoredMultipartFile implements MultipartFile {
        private final String fileName;
        private final byte[] content;

        private StoredMultipartFile(String fileName, byte[] content) {
            this.fileName = fileName == null ? "upload.xlsx" : fileName;
            this.content = content == null ? new byte[0] : content;
        }

        @Override public String getName() { return "file"; }
        @Override public String getOriginalFilename() { return fileName; }
        @Override public String getContentType() {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        @Override public boolean isEmpty() { return content.length == 0; }
        @Override public long getSize() { return content.length; }
        @Override public byte[] getBytes() { return content.clone(); }
        @Override public InputStream getInputStream() { return new java.io.ByteArrayInputStream(content); }
        @Override public void transferTo(File dest) throws IOException {
            java.nio.file.Files.write(dest.toPath(), content);
        }
    }
}
