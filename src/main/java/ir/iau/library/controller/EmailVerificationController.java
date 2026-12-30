package ir.iau.library.controller;

import ir.iau.library.dto.ApiResponse;
import ir.iau.library.dto.ForgotPasswordRequest;
import ir.iau.library.dto.VerifyEmailRequest;
import ir.iau.library.service.EmailVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/email-verification")
@RequiredArgsConstructor
public class EmailVerificationController {
    private final EmailVerificationService service;

    /** Public request endpoint; always returns a generic response for non-enumeration. */
    @PostMapping({"/issue", "/request"})
    public ResponseEntity<ApiResponse<Void>> request(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.accepted().body(ApiResponse.success(null, service.request(request.email())));
    }

    /** The raw verification capability is accepted once and is never returned by the API. */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<Void>> verify(@Valid @RequestBody VerifyEmailRequest request) {
        service.verify(request.token());
        return ResponseEntity.ok(ApiResponse.success(null, "نشانی ایمیل با موفقیت تأیید شد."));
    }
}
