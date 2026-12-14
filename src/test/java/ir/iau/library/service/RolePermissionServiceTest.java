package ir.iau.library.service;

import ir.iau.library.entity.RolePermission;
import ir.iau.library.repository.RolePermissionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RolePermissionServiceTest {

    @Mock private RolePermissionRepository repository;
    @InjectMocks private RolePermissionService service;

    @Test
    void grant_createsWhenMissing() {
        when(repository.existsByRoleNameIgnoreCaseAndPermissionKeyIgnoreCase("LIBRARIAN", "BOOK_WRITE")).thenReturn(false);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RolePermission saved = service.grant("LIBRARIAN", "BOOK_WRITE");

        assertThat(saved.getRoleName()).isEqualTo("LIBRARIAN");
        assertThat(saved.getPermissionKey()).isEqualTo("BOOK_WRITE");
    }

    @Test
    void grant_rejectsBlankInput() {
        assertThatThrownBy(() -> service.grant(" ", "BOOK_WRITE")).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void replaceRolePermissions_deletesAndRecreates() {
        when(repository.existsByRoleNameIgnoreCaseAndPermissionKeyIgnoreCase(anyString(), anyString())).thenReturn(false);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.replaceRolePermissions("ADMIN", List.of("A", "B"));

        verify(repository).deleteByRoleNameIgnoreCase("ADMIN");
        verify(repository, times(2)).save(any(RolePermission.class));
    }
}
