package ir.iau.library.service;

import ir.iau.library.entity.RolePermission;
import ir.iau.library.repository.RolePermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RolePermissionService {
    private final RolePermissionRepository repository;

    @Transactional(readOnly = true)
    public List<RolePermission> listByRole(String roleName) {
        return repository.findByRoleNameIgnoreCaseOrderByPermissionKeyAsc(roleName);
    }

    @Transactional(readOnly = true)
    public List<RolePermission> listAll() { return repository.findAll(); }

    @Transactional
    public RolePermission grant(String roleName, String permissionKey) {
        String role = roleName == null ? "" : roleName.trim().toUpperCase();
        String perm = permissionKey == null ? "" : permissionKey.trim();
        if (role.isEmpty() || perm.isEmpty()) throw new IllegalArgumentException("roleName and permissionKey are required");
        if (repository.existsByRoleNameIgnoreCaseAndPermissionKeyIgnoreCase(role, perm)) {
            return repository.findByRoleNameIgnoreCaseOrderByPermissionKeyAsc(role).stream()
                    .filter(r -> r.getPermissionKey().equalsIgnoreCase(perm)).findFirst().orElseThrow();
        }
        return repository.save(RolePermission.builder().roleName(role).permissionKey(perm).build());
    }

    @Transactional
    public void replaceRolePermissions(String roleName, List<String> permissionKeys) {
        String role = roleName == null ? "" : roleName.trim().toUpperCase();
        if (role.isEmpty()) throw new IllegalArgumentException("roleName is required");
        repository.deleteByRoleNameIgnoreCase(role);
        if (permissionKeys == null) return;
        for (String p : permissionKeys) {
            if (p == null || p.isBlank()) continue;
            if (!repository.existsByRoleNameIgnoreCaseAndPermissionKeyIgnoreCase(role, p.trim())) {
                repository.save(RolePermission.builder().roleName(role).permissionKey(p.trim()).build());
            }
        }
    }
}
