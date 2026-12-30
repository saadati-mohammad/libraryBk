package ir.iau.library.service;

import ir.iau.library.dto.ApiResponse;
import ir.iau.library.dto.FileAttachmentDto;
import ir.iau.library.entity.FileAttachment;
import ir.iau.library.entity.Message;
import ir.iau.library.repository.FileAttachmentRepository;
import ir.iau.library.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class FileService {

    private final FileAttachmentRepository fileAttachmentRepository;
    private final MessageRepository messageRepository;
    private final MessageMapper messageMapper;

    @Value("${app.upload.dir:${user.home}/uploads}")
    private String uploadDir;

    @Value("${app.upload.max-file-size:10485760}") // 10MB
    private long maxFileSize;

    private final List<String> allowedContentTypes = List.of(
            "image/jpeg", "image/png", "image/gif", "image/webp",
            "application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "text/plain", "text/csv"
    );

    /**
     * آپلود فایل جدید
     */
    @Transactional
    public ApiResponse<FileAttachmentDto> uploadFile(MultipartFile file, Long messageId) {
        Path createdFile = null;
        try {
            // Do not put an untrusted client filename into application logs.
            log.info("Starting file upload");

            // اعتبارسنجی فایل
            String validationError = validateFile(file);
            if (validationError != null) {
                return ApiResponse.error(validationError);
            }

            // Every attachment must have an active conversation owner. Reject before writing
            // bytes so invalid/missing message IDs cannot create globally-readable orphans.
            if (messageId == null) {
                return ApiResponse.error("An active message is required for an attachment");
            }
            Message owningMessage = messageRepository.findByIdAndIsActiveTrue(messageId)
                    .orElse(null);
            if (owningMessage == null) {
                return ApiResponse.error("Active message not found");
            }

            // Use the canonical root and create a new file without following/replacing a
            // pre-existing path. The generated filename is unique and server-controlled.
            Path configuredRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(configuredRoot);
            Path uploadPath = configuredRoot.toRealPath();

            String uniqueFileName = generateUniqueFileName(file.getOriginalFilename());
            Path targetLocation = uploadPath.resolve(uniqueFileName).normalize();
            if (!targetLocation.startsWith(uploadPath)) {
                return ApiResponse.error("Invalid storage target");
            }

            createdFile = targetLocation;
            if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                Path rollbackTarget = targetLocation;
                org.springframework.transaction.support.TransactionSynchronizationManager
                        .registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
                            @Override
                            public void afterCompletion(int status) {
                                if (status != org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED) {
                                    deleteCreatedFileQuietly(rollbackTarget);
                                }
                            }
                        });
            }
            try (var input = file.getInputStream()) {
                Files.copy(input, targetLocation);
            }

            // ایجاد رکورد در پایگاه داده
            FileAttachment.FileAttachmentBuilder fileBuilder = FileAttachment.builder()
                    .fileName(uniqueFileName)
                    .originalFileName(file.getOriginalFilename())
                    .contentType(file.getContentType())
                    .fileSize(file.getSize())
                    .filePath(targetLocation.toString())
                    .uploadStatus("COMPLETED");

            // Required association established before file creation.
            fileBuilder.message(owningMessage);

            FileAttachment savedFile = fileAttachmentRepository.save(fileBuilder.build());
            FileAttachmentDto fileDto = messageMapper.toDto(savedFile);

            log.info("File uploaded successfully: {}", uniqueFileName);
            createdFile = null; // Database row now owns the stored file.
            return ApiResponse.success(fileDto, "File uploaded successfully");

        } catch (IOException e) {
            deleteCreatedFileQuietly(createdFile);
            log.error("Error uploading file: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to upload file");
        } catch (Exception e) {
            deleteCreatedFileQuietly(createdFile);
            log.error("Unexpected error uploading file: {}", e.getMessage(), e);
            return ApiResponse.error("Unexpected error occurred while uploading file");
        }
    }

    /**
     * دانلود فایل
     */
    public Resource downloadFile(Long fileId) throws Exception {
        log.info("Downloading file with ID: {}", fileId);

        FileAttachment fileAttachment = fileAttachmentRepository.findById(fileId)
                .orElseThrow(() -> new Exception("File not found"));

        // Defense-in-depth boundary check: even though the path is server-generated, resolve it
        // against the configured upload root and refuse anything that escapes it (guards against
        // a tampered DB row or a future bug). Uses the canonical path so symlinks/`..` cannot
        // walk outside the intended storage directory.
        Path filePath = resolveWithinUploadRoot(fileAttachment.getFilePath());
        if (filePath == null) {
            log.error("Refusing to serve file {} outside the upload root", fileId);
            throw new Exception("File not found");
        }

        Resource resource = new UrlResource(filePath.toUri());

        if (resource.exists() && resource.isReadable()) {
            return resource;
        } else {
            throw new Exception("File not found or not readable");
        }
    }

    /**
     * دریافت اطلاعات فایل
     */
    public FileAttachmentDto getFileInfo(Long fileId) throws Exception {
        log.info("Getting file info for ID: {}", fileId);

        FileAttachment fileAttachment = fileAttachmentRepository.findById(fileId)
                .orElseThrow(() -> new Exception("File not found"));

        return messageMapper.toDto(fileAttachment);
    }

    /**
     * Sender/recipient of the message that owns an attachment.
     *
     * <p>Exposes only the two usernames a controller needs to authorize a caller; the
     * message entity (and its lazy associations) never leaves the transaction.
     */
    public record AttachmentOwnership(String sender, String recipient) {
    }

    /**
     * Ownership of the message that owns {@code fileId}, or empty when the file does not
     * exist or is not attached to any message.
     */
    public Optional<AttachmentOwnership> findAttachmentOwnership(Long fileId) {
        return fileAttachmentRepository.findById(fileId)
                .map(FileAttachment::getMessage)
                .map(FileService::toOwnership);
    }

    /**
     * Ownership of a message, or empty when no such message exists.
     */
    public Optional<AttachmentOwnership> findMessageOwnership(Long messageId) {
        return messageRepository.findById(messageId).map(FileService::toOwnership);
    }

    private static AttachmentOwnership toOwnership(Message message) {
        return new AttachmentOwnership(message.getSender(), message.getRecipient());
    }

    /**
     * دریافت فایل‌های ضمیمه یک پیام
     */
    public ApiResponse<List<FileAttachmentDto>> getMessageFiles(Long messageId) {
        try {
            log.info("Getting files for message ID: {}", messageId);

            List<FileAttachment> files = fileAttachmentRepository.findByMessageId(messageId);
            List<FileAttachmentDto> fileDtos = files.stream()
                    .map(messageMapper::toDto)
                    .collect(Collectors.toList());

            return ApiResponse.success(fileDtos);

        } catch (Exception e) {
            log.error("Error getting message files: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to retrieve message files");
        }
    }

    /**
     * حذف فایل
     */
    @Transactional
    public ApiResponse<String> deleteFile(Long fileId) {
        try {
            log.info("Deleting file with ID: {}", fileId);

            FileAttachment fileAttachment = fileAttachmentRepository.findById(fileId)
                    .orElseThrow(() -> new Exception("File not found"));

            // حذف فایل از دیسک (فقط داخل پوشهٔ آپلود — همان بررسی امنیتی مسیر در downloadFile)
            Path filePath = resolveWithinUploadRoot(fileAttachment.getFilePath());
            if (filePath == null) {
                log.error("Refusing to delete file {} outside the upload root", fileId);
                return ApiResponse.error("File not found");
            }
            if (Files.exists(filePath)) {
                Files.delete(filePath);
                log.info("File deleted from disk: {}", filePath);
            }

            // حذف رکورد از پایگاه داده
            fileAttachmentRepository.delete(fileAttachment);

            log.info("File deleted successfully with ID: {}", fileId);
            return ApiResponse.success("File deleted successfully");

        } catch (Exception e) {
            log.error("Error deleting file: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to delete file: " + e.getMessage());
        }
    }

    /**
     * دریافت آمار فایل‌ها
     */
    public ApiResponse<Object> getFileStats() {
        try {
            log.info("Getting file statistics");

            List<FileAttachment> allFiles = fileAttachmentRepository.findAll();
            Long totalSize = fileAttachmentRepository.getTotalFileSize();
            List<Object[]> fileCountByType = fileAttachmentRepository.getFileCountByType();

            Map<String, Object> stats = new HashMap<>();
            stats.put("totalFiles", allFiles.size());
            stats.put("totalSize", totalSize);
            stats.put("averageSize", allFiles.isEmpty() ? 0 : totalSize / allFiles.size());

            Map<String, Long> filesByType = new HashMap<>();
            for (Object[] result : fileCountByType) {
                filesByType.put((String) result[0], (Long) result[1]);
            }
            stats.put("filesByType", filesByType);

            return ApiResponse.success(stats);

        } catch (Exception e) {
            log.error("Error getting file stats: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to retrieve file statistics");
        }
    }

    /**
     * Resolves a stored file path against the configured upload root and returns the
     * normalized absolute path only if it stays inside that root. Returns {@code null}
     * when the path escapes the root (guards against a tampered DB row or a future bug).
     * Uses absolute+normalize so {@code ..} and symlink targets cannot walk outside.
     */
    private Path resolveWithinUploadRoot(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return null;
        }
        try {
            Path configuredRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
            if (!Files.isDirectory(configuredRoot)) return null;
            Path realRoot = configuredRoot.toRealPath();
            Path candidate = Paths.get(storedPath).toAbsolutePath().normalize();
            if (!candidate.startsWith(configuredRoot)
                    || Files.isSymbolicLink(candidate)
                    || !Files.exists(candidate, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                return null;
            }

            // Resolve every symbolic-link component before serving or deleting bytes.
            Path realFile = candidate.toRealPath();
            return realFile.startsWith(realRoot)
                    && Files.isRegularFile(realFile, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                    ? realFile : null;
        } catch (IOException | java.nio.file.InvalidPathException invalidPath) {
            return null;
        }
    }

    private static void deleteCreatedFileQuietly(Path path) {
        if (path == null) return;
        try {
            Files.deleteIfExists(path);
        } catch (IOException cleanupFailure) {
            log.warn("Could not remove incomplete uploaded file after persistence failure");
        }
    }

    /**
     * اعتبارسنجی فایل
     */
    private String validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            return "File is empty";
        }

        if (file.getSize() > maxFileSize) {
            return "File size exceeds maximum allowed size (" + (maxFileSize / 1024 / 1024) + "MB)";
        }

        String contentType = file.getContentType();
        if (contentType == null || !allowedContentTypes.contains(contentType)) {
            return "File type not allowed. Allowed types: " + String.join(", ", allowedContentTypes);
        }

        String filename = file.getOriginalFilename();
        if (filename == null || filename.trim().isEmpty()) {
            return "File name is required";
        }

        // بررسی کاراکترهای غیرمجاز در نام فایل
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return "File name contains invalid characters";
        }

        return null; // فایل معتبر است
    }

    /**
     * تولید نام فایل یکتا
     */
    /**
     * Builds a safe, unique storage name from a client-supplied original filename.
     *
     * <p>Hardened against path traversal and header injection:
     * <ul>
     *   <li>any directory component is discarded ({@code Paths.get(name).getFileName()}),</li>
     *   <li>the base name is reduced to a strict {@code [A-Za-z0-9_-]} charset,</li>
     *   <li>dot-runs are collapsed and leading dots removed, so no {@code ..} survives,</li>
     *   <li>the extension is taken from the sanitized name and reduced to a short,
     *       safe {@code [a-z0-9]} value, so no quotes/CR/LF reach the Content-Disposition header,</li>
     *   <li>an empty result falls back to {@code "file"}.</li>
     * </ul>
     * The timestamp + random suffix guarantee uniqueness regardless of the input.
     */
    private String generateUniqueFileName(String originalFilename) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String uuid = UUID.randomUUID().toString().substring(0, 8);

        // Discard any path component the client may have supplied (../, C:\, etc.).
        String bare = "file";
        if (originalFilename != null && !originalFilename.isBlank()) {
            String leaf = Paths.get(originalFilename).getFileName().toString();
            if (!leaf.isBlank()) {
                bare = leaf;
            }
        }

        // Split off the extension from the sanitized leaf, then sanitize each part.
        String rawExtension = "";
        int dot = bare.lastIndexOf('.');
        if (dot >= 0 && dot < bare.length() - 1) {
            rawExtension = bare.substring(dot + 1);
            bare = bare.substring(0, dot);
        }

        String baseName = bare.replaceAll("[^A-Za-z0-9_-]", "_").replaceAll("_+", "_");
        if (baseName.isBlank()) {
            baseName = "file";
        }

        String extension = rawExtension.replaceAll("[^A-Za-z0-9]", "").toLowerCase();
        String suffix = extension.isEmpty() ? "" : "." + extension;

        return baseName + "_" + timestamp + "_" + uuid + suffix;
    }

    /**
     * دریافت آیکون فایل بر اساس نوع
     */
    public String getFileIcon(String contentType) {
        if (contentType == null) return "📎";

        if (contentType.startsWith("image/")) return "🖼️";
        if (contentType.startsWith("video/")) return "🎥";
        if (contentType.startsWith("audio/")) return "🎵";
        if (contentType.contains("pdf")) return "📄";
        if (contentType.contains("word")) return "📝";
        if (contentType.contains("excel")) return "📊";
        if (contentType.contains("powerpoint")) return "📊";
        if (contentType.equals("text/plain")) return "📄";
        if (contentType.equals("text/csv")) return "📊";

        return "📎";
    }

    /**
     * پاک‌سازی فایل‌های موقت و آپلود نشده
     */
    @Transactional
    public void cleanupIncompleteUploads() {
        try {
            log.info("Starting cleanup of incomplete uploads");

            List<FileAttachment> incompleteFiles = fileAttachmentRepository.findIncompleteUploads();

            for (FileAttachment file : incompleteFiles) {
                // حذف فایل از دیسک اگر وجود دارد (با همان بررسی مرز پوشهٔ آپلود)
                Path filePath = resolveWithinUploadRoot(file.getFilePath());
                if (filePath != null && Files.exists(filePath)) {
                    Files.delete(filePath);
                }

                // حذف رکورد از پایگاه داده
                fileAttachmentRepository.delete(file);
            }

            log.info("Cleanup completed. Removed {} incomplete files", incompleteFiles.size());

        } catch (Exception e) {
            log.error("Error during cleanup: {}", e.getMessage(), e);
        }
    }
}