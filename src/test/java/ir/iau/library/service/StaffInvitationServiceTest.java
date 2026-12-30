package ir.iau.library.service;

import ir.iau.library.dto.AcceptStaffInvitationRequest;
import ir.iau.library.dto.InviteStaffRequest;
import ir.iau.library.dto.StaffAccountDto;
import ir.iau.library.entity.StaffInvitation;
import ir.iau.library.entity.StaffRole;
import ir.iau.library.repository.StaffInvitationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class StaffInvitationServiceTest {

    private StaffInvitationRepository invitations;
    private StaffAccountService staffAccounts;
    private ObjectProvider<JavaMailSender> mailSenders;
    private JavaMailSender mailSender;
    private TransactionTemplate transactions;
    private StaffInvitationService service;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        invitations = mock(StaffInvitationRepository.class);
        staffAccounts = mock(StaffAccountService.class);
        mailSenders = mock(ObjectProvider.class);
        mailSender = mock(JavaMailSender.class);
        transactions = mock(TransactionTemplate.class);

        when(mailSenders.getIfAvailable()).thenReturn(mailSender);
        when(transactions.execute(any())).thenAnswer(invocation ->
                ((org.springframework.transaction.support.TransactionCallback<?>) invocation.getArgument(0))
                        .doInTransaction(null));
        doAnswer(invocation -> {
            ((Consumer<org.springframework.transaction.TransactionStatus>) invocation.getArgument(0)).accept(null);
            return null;
        }).when(transactions).executeWithoutResult(any());

        service = new StaffInvitationService(invitations, staffAccounts, mailSenders, transactions);
        ReflectionTestUtils.setField(service, "publicUrl", "https://library.example.test");
        ReflectionTestUtils.setField(service, "fromAddress", "no-reply@example.test");
        ReflectionTestUtils.setField(service, "mailHost", "smtp.example.test");
    }

    @Test
    void inviteStoresOnlyDigestAndSendsRawCapabilityToInvitedAddress() {
        when(invitations.findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
                eq("new.staff@example.test"), any(Instant.class))).thenReturn(Optional.empty());
        when(invitations.save(any(StaffInvitation.class))).thenAnswer(invocation -> {
            StaffInvitation invitation = invocation.getArgument(0);
            invitation.setId(42L);
            return invitation;
        });

        String response = service.invite(new InviteStaffRequest(
                " New.Staff@Example.Test ", StaffRole.LIBRARIAN));

        org.mockito.ArgumentCaptor<StaffInvitation> savedCaptor =
                org.mockito.ArgumentCaptor.forClass(StaffInvitation.class);
        verify(invitations).save(savedCaptor.capture());
        StaffInvitation persisted = savedCaptor.getValue();
        assertThat(persisted.getTokenHash()).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(persisted.getExpiresAt()).isAfter(persisted.getCreatedAt());
        assertThat(persisted.getEmail()).isEqualTo("new.staff@example.test");
        assertThat(response).contains("دعوت‌نامه");

        org.mockito.ArgumentCaptor<SimpleMailMessage> mailCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertThat(mailCaptor.getValue().getTo()).containsExactly("new.staff@example.test");
        assertThat(mailCaptor.getValue().getText()).contains("/accept-invitation#token=");
        assertThat(mailCaptor.getValue().getText()).doesNotContain(persisted.getTokenHash());
        verify(invitations).deleteByEmailIgnoreCaseAndAcceptedAtIsNullAndIdNot(
                "new.staff@example.test", 42L);
    }

    @Test
    void inviteFailsClosedWhenMailTransportIsNotConfigured() {
        ReflectionTestUtils.setField(service, "mailHost", "");

        assertThatThrownBy(() -> service.invite(new InviteStaffRequest(
                "new.staff@example.test", StaffRole.LIBRARIAN)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verifyNoInteractions(invitations, mailSender);
    }

    @Test
    void failedInvitationDeliveryDeletesTheUndeliveredCapability() {
        when(invitations.findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
                eq("new.staff@example.test"), any(Instant.class))).thenReturn(Optional.empty());
        when(invitations.save(any(StaffInvitation.class))).thenAnswer(invocation -> {
            StaffInvitation invitation = invocation.getArgument(0);
            invitation.setId(43L);
            return invitation;
        });
        doThrow(new org.springframework.mail.MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> service.invite(new InviteStaffRequest(
                "new.staff@example.test", StaffRole.LIBRARIAN)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));

        verify(invitations).deleteById(43L);
        verify(invitations, never()).deleteByEmailIgnoreCaseAndAcceptedAtIsNullAndIdNot(anyString(), any());
    }

    @Test
    void acceptCreatesStaffAccountAndConsumesInvitationInSameFlow() throws Exception {
        String rawToken = "staff-invitation-capability-token-123456";
        String digest = sha256(rawToken);
        StaffInvitation invitation = invitation(digest, Instant.now().plusSeconds(3600));
        when(invitations.findByTokenHashForUpdate(digest)).thenReturn(Optional.of(invitation));
        StaffAccountDto expected = new StaffAccountDto(
                9L, "new.librarian", "کتابدار جدید", "new.staff@example.test",
                "LIBRARIAN", true, Instant.now(), Instant.now());
        when(staffAccounts.create(any())).thenReturn(expected);
        when(invitations.save(any(StaffInvitation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StaffAccountDto created = service.accept(new AcceptStaffInvitationRequest(
                rawToken, "new.librarian", "کتابدار جدید", "a-very-strong-password"));

        assertThat(created).isEqualTo(expected);
        assertThat(invitation.getAcceptedAt()).isNotNull();
        verify(staffAccounts).create(argThat(request ->
                request.username().equals("new.librarian")
                        && request.email().equals("new.staff@example.test")
                        && request.role() == StaffRole.LIBRARIAN
                        && request.password().equals("a-very-strong-password")));
        verify(invitations).save(invitation);
    }

    @Test
    void invalidOrExpiredInvitationCannotCreateAccount() throws Exception {
        String rawToken = "expired-staff-invitation-capability-123";
        String digest = sha256(rawToken);
        StaffInvitation invitation = invitation(digest, Instant.now().minusSeconds(1));
        when(invitations.findByTokenHashForUpdate(digest)).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(new AcceptStaffInvitationRequest(
                rawToken, "new.librarian", "کتابدار جدید", "a-very-strong-password")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
                        .isEqualTo(HttpStatus.GONE));

        verifyNoInteractions(staffAccounts);
        verify(invitations, never()).save(any(StaffInvitation.class));
    }

    @Test
    void duplicateUsernameDoesNotConsumeTheInvitation() throws Exception {
        String rawToken = "duplicate-staff-invitation-capability-123";
        String digest = sha256(rawToken);
        StaffInvitation invitation = invitation(digest, Instant.now().plusSeconds(3600));
        when(invitations.findByTokenHashForUpdate(digest)).thenReturn(Optional.of(invitation));
        when(staffAccounts.create(any())).thenThrow(new IllegalStateException("Username is already in use"));

        assertThatThrownBy(() -> service.accept(new AcceptStaffInvitationRequest(
                rawToken, "existing.user", "کارمند جدید", "a-very-strong-password")))
                .isInstanceOf(IllegalStateException.class);

        assertThat(invitation.getAcceptedAt()).isNull();
        verify(invitations, never()).save(any(StaffInvitation.class));
    }

    @Test
    void acceptedInvitationCannotBeReplayed() throws Exception {
        String rawToken = "already-used-staff-invitation-123456";
        String digest = sha256(rawToken);
        StaffInvitation invitation = invitation(digest, Instant.now().plusSeconds(3600));
        invitation.setAcceptedAt(Instant.now());
        when(invitations.findByTokenHashForUpdate(digest)).thenReturn(Optional.of(invitation));

        assertThatThrownBy(() -> service.accept(new AcceptStaffInvitationRequest(
                rawToken, "new.librarian", "کتابدار جدید", "a-very-strong-password")))
                .isInstanceOf(ResponseStatusException.class);

        verifyNoInteractions(staffAccounts);
    }

    private static StaffInvitation invitation(String hash, Instant expiresAt) {
        return StaffInvitation.builder()
                .id(7L)
                .email("new.staff@example.test")
                .role(StaffRole.LIBRARIAN.name())
                .tokenHash(hash)
                .createdAt(Instant.now().minusSeconds(60))
                .expiresAt(expiresAt)
                .build();
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
