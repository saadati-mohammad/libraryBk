package ir.iau.library.repository;

import ir.iau.library.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {
    List<RolePermission> findByRoleNameIgnoreCaseOrderByPermissionKeyAsc(String roleName);
    boolean existsByRoleNameIgnoreCaseAndPermissionKeyIgnoreCase(String roleName, String permissionKey);
    @Modifying
    @Transactional
    void deleteByRoleNameIgnoreCase(String roleName);
}
