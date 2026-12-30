package ir.iau.library.service;

import ir.iau.library.dto.UpdateStaffAccountRequest;
import ir.iau.library.entity.StaffAccount;
import ir.iau.library.entity.StaffRole;
import ir.iau.library.repository.MemberAccountRepository;
import ir.iau.library.repository.StaffAccountRepository;
import ir.iau.library.security.AdminCredentials;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffAccountServiceTest {

    @Mock private StaffAccountRepository staffAccounts;
    @Mock private MemberAccountRepository memberAccounts;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AdminCredentials adminCredentials;

    @InjectMocks private StaffAccountService service;

    private StaffAccount account(StaffRole role, boolean active, long authVersion) {
        StaffAccount account = new StaffAccount();
        account.setId(7L);
        account.setUsername("operator");
        account.setDisplayName("Operator");
        account.setEmail("operator@example.test");
        account.setPasswordHash("old-hash");
        account.setRole(role);
        account.setActive(active);
        account.setAuthVersion(authVersion);
        account.setCreatedAt(Instant.now());
        account.setUpdatedAt(Instant.now());
        return account;
    }

    private void stubAccount(StaffAccount account) {
        when(staffAccounts.findById(7L)).thenReturn(Optional.of(account));
        when(staffAccounts.findByEmailIgnoreCase("operator@example.test")).thenReturn(Optional.empty());
        when(memberAccounts.findByPersonEmailIgnoreCase("operator@example.test")).thenReturn(Optional.empty());
    }

    @Test
    void roleChangeInvalidatesPreviouslyIssuedTokens() {
        StaffAccount account = account(StaffRole.LIBRARIAN, true, 4L);
        stubAccount(account);

        service.update(7L, new UpdateStaffAccountRequest(
                "Operator", "operator@example.test", StaffRole.ADMIN, null), "admin");

        assertThat(account.getRole()).isEqualTo(StaffRole.ADMIN);
        assertThat(account.getAuthVersion()).isEqualTo(5L);
    }

    @Test
    void passwordChangeInvalidatesPreviouslyIssuedTokens() {
        StaffAccount account = account(StaffRole.LIBRARIAN, true, 2L);
        stubAccount(account);
        when(passwordEncoder.encode("new-strong-password")).thenReturn("new-hash");

        service.update(7L, new UpdateStaffAccountRequest(
                "Operator", "operator@example.test", StaffRole.LIBRARIAN, "new-strong-password"), "admin");

        assertThat(account.getPasswordHash()).isEqualTo("new-hash");
        assertThat(account.getAuthVersion()).isEqualTo(3L);
    }

    @Test
    void deactivateAndReactivateEachInvalidateOldTokensOnlyOncePerTransition() {
        StaffAccount account = account(StaffRole.LIBRARIAN, true, 8L);
        stubAccount(account);

        service.deactivate(7L, "admin");
        assertThat(account.isActive()).isFalse();
        assertThat(account.getAuthVersion()).isEqualTo(9L);

        service.deactivate(7L, "admin");
        assertThat(account.getAuthVersion()).isEqualTo(9L);

        service.reactivate(7L);
        assertThat(account.isActive()).isTrue();
        assertThat(account.getAuthVersion()).isEqualTo(10L);

        service.reactivate(7L);
        assertThat(account.getAuthVersion()).isEqualTo(10L);
    }

    @Test
    void displayNameOnlyChangeDoesNotInvalidateSessions() {
        StaffAccount account = account(StaffRole.LIBRARIAN, true, 11L);
        stubAccount(account);

        service.update(7L, new UpdateStaffAccountRequest(
                "New Display Name", "operator@example.test", StaffRole.LIBRARIAN, null), "admin");

        assertThat(account.getAuthVersion()).isEqualTo(11L);
        assertThat(account.getDisplayName()).isEqualTo("New Display Name");
    }

    @Test
    void emailChangeInvalidatesPreviouslyIssuedTokens() {
        StaffAccount account = account(StaffRole.LIBRARIAN, true, 11L);
        when(staffAccounts.findById(7L)).thenReturn(Optional.of(account));
        when(staffAccounts.findByEmailIgnoreCase("new@example.test")).thenReturn(Optional.empty());
        when(memberAccounts.findByPersonEmailIgnoreCase("new@example.test")).thenReturn(Optional.empty());

        service.update(7L, new UpdateStaffAccountRequest(
                "Operator", "new@example.test", StaffRole.LIBRARIAN, null), "admin");

        assertThat(account.getEmail()).isEqualTo("new@example.test");
        assertThat(account.getAuthVersion()).isEqualTo(12L);
    }
}
