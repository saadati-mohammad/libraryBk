package ir.iau.library.security;

import ir.iau.library.repository.RolePermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PermissionGuard {
    private final RolePermissionRepository repository;

    public void require(String role, String permission) {
        if (!has(role, permission)) {
            throw new AccessDeniedException("Missing permission: " + permission);
        }
    }

    public boolean has(String role, String permission) {
        if (role == null || permission == null) return false;
        return repository.existsByRoleNameIgnoreCaseAndPermissionKeyIgnoreCase(role, permission);
    }

    public String currentRole() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null) return null;
        return a.getAuthorities().stream().map(g -> g.getAuthority())
                .filter(x -> x.startsWith("ROLE_")).map(x -> x.substring(5)).findFirst().orElse(null);
    }
}
