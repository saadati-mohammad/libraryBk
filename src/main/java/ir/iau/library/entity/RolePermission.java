package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "role_permission", uniqueConstraints = @UniqueConstraint(name = "uk_role_permission", columnNames = {"role_name", "permission_key"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RolePermission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "role_name", nullable = false, length = 64)
    private String roleName;

    @Column(name = "permission_key", nullable = false, length = 120)
    private String permissionKey;
}
