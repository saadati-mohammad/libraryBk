package ir.iau.library.controller;

import ir.iau.library.entity.RolePermission;
import ir.iau.library.service.RolePermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/role-permissions")
@RequiredArgsConstructor
public class RolePermissionController {
    private final RolePermissionService service;

    @GetMapping
    public List<RolePermission> listAll() {
        return service.listAll();
    }

    @GetMapping("/{roleName}")
    public List<RolePermission> listByRole(@PathVariable String roleName) {
        return service.listByRole(roleName);
    }

    /**
     * Stored role-permission rows are not consulted by SecurityConfig. Until dynamic
     * authorization is enforced consistently, writes are disabled to avoid implying
     * that changing this table changes what a user can actually access.
     */
    @PostMapping
    public ResponseEntity<Map<String, String>> grant() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "DYNAMIC_RBAC_NOT_IMPLEMENTED",
                "message", "Role permissions are currently informational; dynamic enforcement is not available."));
    }

    @PutMapping("/{roleName}")
    public ResponseEntity<Map<String, String>> replace(@PathVariable String roleName) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "DYNAMIC_RBAC_NOT_IMPLEMENTED",
                "message", "Role permissions are currently informational; dynamic enforcement is not available."));
    }
}
