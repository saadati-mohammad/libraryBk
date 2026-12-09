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
    public List<RolePermission> listAll() { return service.listAll(); }

    @GetMapping("/{roleName}")
    public List<RolePermission> listByRole(@PathVariable String roleName) { return service.listByRole(roleName); }

    @PostMapping
    public ResponseEntity<RolePermission> grant(@RequestBody Map<String, String> body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.grant(body.get("roleName"), body.get("permissionKey")));
    }

    @PutMapping("/{roleName}")
    public List<RolePermission> replace(@PathVariable String roleName, @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<String> keys = (List<String>) body.get("permissionKeys");
        service.replaceRolePermissions(roleName, keys);
        return service.listByRole(roleName);
    }
}
