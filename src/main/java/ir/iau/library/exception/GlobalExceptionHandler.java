package ir.iau.library.exception;

import ir.iau.library.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private ResponseEntity<ApiResponse<Object>> body(HttpStatus status, String code, String message, HttpServletRequest req) {
        return body(status, code, message, req, null);
    }

    private ResponseEntity<ApiResponse<Object>> body(HttpStatus status, String code, String message, HttpServletRequest req, List<Map<String, String>> errors) {
        String path = req == null ? null : req.getRequestURI();
        return ResponseEntity.status(status).body(ApiResponse.error(code, message, status.value(), path, errors));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest req) {
        log.warn("Validation error: {}", ex.getMessage());
        List<Map<String, String>> errors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.add(Map.of("field", error.getField(), "message", String.valueOf(error.getDefaultMessage())));
        }
        String msg = "خطای اعتبارسنجی: " + errors.stream().map(e -> e.get("field") + ": " + e.get("message")).collect(Collectors.joining(", "));
        return body(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", msg, req, errors);
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<Object>> handleBindException(BindException ex, HttpServletRequest req) {
        log.warn("Bind error: {}", ex.getMessage());
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of("field", error.getField(), "message", String.valueOf(error.getDefaultMessage())))
                .collect(Collectors.toList());
        String msg = "خطای اعتبارسنجی: " + errors.stream().map(e -> e.get("field") + ": " + e.get("message")).collect(Collectors.joining(", "));
        return body(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", msg, req, errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleConstraintViolationException(ConstraintViolationException ex, HttpServletRequest req) {
        log.warn("Constraint violation: {}", ex.getMessage());
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
                .map(v -> Map.of("field", String.valueOf(v.getPropertyPath()), "message", String.valueOf(v.getMessage())))
                .collect(Collectors.toList());
        String msg = "خطای اعتبارسنجی: " + errors.stream().map(e -> e.get("field") + ": " + e.get("message")).collect(Collectors.joining(", "));
        return body(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", msg, req, errors);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Object>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        log.warn("File size exceeded: {}", ex.getMessage());
        return body(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE", "حجم فایل بیش از حد مجاز است", req);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiResponse<Object>> handleMissingServletRequestPart(MissingServletRequestPartException ex, HttpServletRequest req) {
        log.warn("Missing multipart part: {}", ex.getRequestPartName());
        return body(HttpStatus.BAD_REQUEST, "MISSING_PART", "بخش «" + ex.getRequestPartName() + "» در درخواست ارسال نشده است", req);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Object>> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER", "پارامتر الزامی ارسال نشده: " + ex.getParameterName(), req);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponse<Object>> handleMultipartException(MultipartException ex, HttpServletRequest req) {
        log.warn("Invalid multipart request: {}", ex.getMessage());
        return body(HttpStatus.BAD_REQUEST, "INVALID_MULTIPART", "درخواست چندبخشی نامعتبر است؛ فایل یا داده ارسال نشده است", req);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        log.warn("Unsupported media type: {}", ex.getContentType());
        return body(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "نوع محتوای درخواست پشتیبانی نمی‌شود", req);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return body(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "متد درخواست پشتیبانی نمی‌شود", req);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoHandlerFound(NoHandlerFoundException ex, HttpServletRequest req) {
        log.warn("No handler found for: {} {}", ex.getHttpMethod(), ex.getRequestURL());
        return body(HttpStatus.NOT_FOUND, "NOT_FOUND", "صفحه یا سرویس مورد نظر یافت نشد", req);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Object>> handleAuthenticationException(AuthenticationException ex, HttpServletRequest req) {
        log.warn("Authentication failed: {}", ex.getMessage());
        return body(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "نام کاربری یا رمز عبور نادرست است", req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        log.warn("Access denied: {}", ex.getMessage());
        return body(HttpStatus.FORBIDDEN, "FORBIDDEN", "دسترسی مجاز نیست", req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoResourceFound(NoResourceFoundException ex, HttpServletRequest req) {
        log.warn("No resource found for: {}", ex.getResourcePath());
        return body(HttpStatus.NOT_FOUND, "NOT_FOUND", "صفحه یا سرویس مورد نظر یافت نشد", req);
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ApiResponse<Object>> handleSecurityException(SecurityException ex, HttpServletRequest req) {
        log.warn("Security exception: {}", ex.getMessage());
        return body(HttpStatus.FORBIDDEN, "FORBIDDEN", "دسترسی غیرمجاز", req);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalArgumentException(IllegalArgumentException ex, HttpServletRequest req) {
        log.warn("Illegal argument: {}", ex.getMessage());
        return body(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage() != null ? ex.getMessage() : "پارامتر ورودی نامعتبر", req);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiResponse<Object>> handleIllegalStateException(IllegalStateException ex, HttpServletRequest req) {
        log.warn("Business rule violation: {}", ex.getMessage());
        return body(HttpStatus.CONFLICT, "BUSINESS_RULE_VIOLATION", ex.getMessage(), req);
    }

    @ExceptionHandler(jakarta.persistence.EntityNotFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleEntityNotFound(jakarta.persistence.EntityNotFoundException ex, HttpServletRequest req) {
        log.warn("Entity not found: {}", ex.getMessage());
        return body(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause() != null ? ex.getMostSpecificCause().getMessage() : ex.getMessage());
        return body(HttpStatus.CONFLICT, "DATA_INTEGRITY_VIOLATION", "داده تکراری یا مغایر با محدودیت‌های پایگاه داده است", req);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, "TYPE_MISMATCH", "نوع پارامتر ورودی نامعتبر است: " + ex.getName(), req);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Object>> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        log.warn("Unreadable message: {}", ex.getMessage());
        return body(HttpStatus.BAD_REQUEST, "MALFORMED_JSON", "بدنه درخواست نامعتبر است", req);
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiResponse<Object>> handleBadProperty(PropertyReferenceException ex, HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, "INVALID_SORT_PROPERTY", "فیلد مرتب‌سازی نامعتبر است: " + ex.getPropertyName(), req);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResponse<Object>> handleResponseStatus(ResponseStatusException ex, HttpServletRequest req) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String msg = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        return body(status, status.name(), msg, req);
    }

    @ExceptionHandler(jakarta.persistence.OptimisticLockException.class)
    public ResponseEntity<ApiResponse<Object>> handleOptimisticLock(jakarta.persistence.OptimisticLockException ex, HttpServletRequest req) {
        log.warn("Optimistic lock conflict: {}", ex.getMessage());
        return body(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "رکورد توسط کاربر دیگری تغییر کرده است؛ لطفاً دوباره تلاش کنید", req);
    }

    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Object>> handleOptimisticLockSpring(org.springframework.orm.ObjectOptimisticLockingFailureException ex, HttpServletRequest req) {
        log.warn("Optimistic lock conflict: {}", ex.getMessage());
        return body(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "رکورد توسط کاربر دیگری تغییر کرده است؛ لطفاً دوباره تلاش کنید", req);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Object>> handleRuntimeException(RuntimeException ex, HttpServletRequest req) {
        log.error("Runtime exception occurred: {}", ex.getMessage(), ex);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "خطای داخلی سرور. لطفاً دوباره تلاش کنید", req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleGenericException(Exception ex, HttpServletRequest req) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "خطای غیرمنتظره رخ داد", req);
    }
}
