package ir.iau.library.service;

import ir.iau.library.entity.EmailVerificationToken;
import ir.iau.library.repository.EmailVerificationTokenRepository;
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
import static org.mockito.Mockito.*;

class EmailVerificationServiceTest {

    private EmailVerificationTokenRepository tokens;
    private ObjectProvider<JavaMailSender> mailSenders;
    private JavaMailSender mailSender;
    private TransactionTemplate transactions;
    private EmailVerificationService service;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        tokens = mock(EmailVerificationTokenRepository.class);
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

        service = new EmailVerificationService(tokens, mailSenders, transactions);
        ReflectionTestUtils.setField(service, "registrationEnabled", true);
        ReflectionTestUtils.setField(service, "publicUrl", "https://library.example.test");
        ReflectionTestUtils.setField(service, "fromAddress", "no-reply@example.test");
        ReflectionTestUtils.setField(service, "mailHost", "smtp.example.test");
    }

    @Test
    void requestStoresOnlySha256DigestAndSendsRawCapabilityOnlyByEmail() {
        when(tokens.findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
                eq("member@example.test"), any(Instant.class))).thenReturn(Optional.empty());
        when(tokens.save(any(EmailVerificationToken.class))).thenAnswer(invocation -> {
            EmailVerificationToken token = invocation.getArgument(0);
            token.setId(42L);
            return token;
        });

        String message = service.request(" Member@Example.Test ");

        org.mockito.ArgumentCaptor<EmailVerificationToken> tokenCaptor =
                org.mockito.ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokens).save(tokenCaptor.capture());
        EmailVerificationToken persisted = tokenCaptor.getValue();
        assertThat(persisted.getTokenHash()).hasSize(64);
        assertThat(persisted.getTokenHash()).matches("[0-9a-f]{64}");
        assertThat(persisted.getExpiresAt()).isAfter(persisted.getCreatedAt());
        assertThat(message).contains("ارسال می‌شود");

        org.mockito.ArgumentCaptor<SimpleMailMessage> mailCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertThat(mailCaptor.getValue().getTo()).containsExactly("member@example.test");
        assertThat(mailCaptor.getValue().getText()).contains("/verify-email#token=");
        assertThat(mailCaptor.getValue().getText()).doesNotContain(persisted.getTokenHash());
        verify(transactions).executeWithoutResult(any());
        verify(tokens).deleteByEmailIgnoreCaseAndUsedAtIsNullAndIdNot("member@example.test", 42L);
    }

    @Test
    void requestFailsClosedWhenMailHostIsMissing() {
        ReflectionTestUtils.setField(service, "mailHost", "");

        assertThatThrownBy(() -> service.request("member@example.test"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verifyNoInteractions(tokens, mailSender);
    }

    @Test
    void failedSmtpDeliveryDeletesTheUndeliveredVerificationCapability() {
        when(tokens.findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
                eq("member@example.test"), any(Instant.class))).thenReturn(Optional.empty());
        when(tokens.save(any(EmailVerificationToken.class))).thenAnswer(invocation -> {
            EmailVerificationToken token = invocation.getArgument(0);
            token.setId(43L);
            return token;
        });
        doThrow(new org.springframework.mail.MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> service.request("member@example.test"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verify(tokens).deleteById(43L);
    }

    @Test
    void verifyConsumesValidTokenExactlyOnce() throws Exception {
        String rawToken = "one-time-verification-token-value-123456";
        String digest = sha256(rawToken);
        EmailVerificationToken token = EmailVerificationToken.builder()
                .id(1L).email("member@example.test").tokenHash(digest)
                .createdAt(Instant.now().minusSeconds(10))
                .expiresAt(Instant.now().plusSeconds(600)).build();
        when(tokens.findByTokenHashForUpdate(digest)).thenReturn(Optional.of(token));
        when(tokens.save(any(EmailVerificationToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.verify(rawToken);

        assertThat(token.getUsedAt()).isNotNull();
        verify(tokens).save(token);
    }

    @Test
    void verifyRejectsExpiredAndAlreadyUsedTokens() throws Exception {
        String rawToken = "another-one-time-verification-token-123";
        String digest = sha256(rawToken);
        EmailVerificationToken expired = EmailVerificationToken.builder()
                .id(2L).email("member@example.test").tokenHash(digest)
                .createdAt(Instant.now().minusSeconds(3600))
                .expiresAt(Instant.now().minusSeconds(1)).build();
        when(tokens.findByTokenHashForUpdate(digest)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.verify(rawToken))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode())
                        .isEqualTo(HttpStatus.GONE));
        verify(tokens, never()).save(any(EmailVerificationToken.class));

        expired.setUsedAt(Instant.now());
        expired.setExpiresAt(Instant.now().plusSeconds(600));
        assertThatThrownBy(() -> service.verify(rawToken))
                .isInstanceOf(ResponseStatusException.class);
        verify(tokens, never()).save(any(EmailVerificationToken.class));
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
