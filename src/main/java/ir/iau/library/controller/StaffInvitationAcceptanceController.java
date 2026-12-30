package ir.iau.library.controller;

import ir.iau.library.dto.AcceptStaffInvitationRequest;
import ir.iau.library.dto.ApiResponse;
import ir.iau.library.dto.StaffAccountDto;
import ir.iau.library.service.StaffInvitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/staff-invitations")
@RequiredArgsConstructor
public class StaffInvitationAcceptanceController {
    private final StaffInvitationService service;

    @PostMapping("/accept")
    public ResponseEntity<ApiResponse<StaffAccountDto>> accept(
            @Valid @RequestBody AcceptStaffInvitationRequest request) {
        StaffAccountDto account = service.accept(request);
        return ResponseEntity.ok(ApiResponse.success(account,
                "حساب کارکنان ساخته شد؛ اکنون می‌توانید وارد شوید."));
    }
}
