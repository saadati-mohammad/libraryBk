package ir.iau.library.service;

import ir.iau.library.entity.EmailVerificationToken;
import ir.iau.library.repository.EmailVerificationTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String GENERIC_RESPONSE =
            "اگر نشانی ایمیل معتبر باشد، پیوند تأیید برای آن ارسال می‌شود.";

    private final EmailVerificationTokenRepository tokens;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.registration.enabled:true}")
    private boolean registrationEnabled;

    @Value("${app.password-reset.public-url:}")
    private String publicUrl;

    @Value("${spring.mail.from:}")
    private String fromAddress;

    @Value("${spring.mail.host:}")
    private String mailHost;

    public String request(String requestedEmail) {
        if (!registrationEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Member registration is not available");
        }

        // Check transport configuration before doing any account lookup. The same
        // response is returned for every address, preventing account enumeration.
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (sender == null || publicUrl == null || publicUrl.isBlank()
                || fromAddress == null || fromAddress.isBlank()
                || mailHost == null || mailHost.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email verification delivery is not configured");
        }
        if (requestedEmail == null || requestedEmail.isBlank()) return GENERIC_RESPONSE;

        String email = requestedEmail.strip().toLowerCase(Locale.ROOT);
        PreparedVerification prepared = transactionTemplate.execute(status -> prepare(email));
        if (prepared == null) return GENERIC_RESPONSE;

        try {
            sender.send(prepared.message());
        } catch (RuntimeException ignoredDeliveryFailure) {
            try {
                transactionTemplate.executeWithoutResult(status -> tokens.deleteById(prepared.tokenId()));
            } catch (RuntimeException cleanupFailure) {
                // The raw capability is never logged. A later cleanup job removes the row.
            }
            // Do not propagate provider exceptions: they may retain the failed mail body and raw token.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email verification could not be delivered. Check the mail provider configuration.");
        }

        try {
            transactionTemplate.executeWithoutResult(status ->
                    tokens.deleteByEmailIgnoreCaseAndUsedAtIsNullAndIdNot(email, prepared.tokenId()));
        } catch (RuntimeException cleanupFailure) {
            // The new token is already persisted and delivered; do not make a valid
            // verification link appear to have failed because old-token cleanup failed.
        }
        return GENERIC_RESPONSE;
    }

    private record PreparedVerification(Long tokenId, SimpleMailMessage message) {}

    private PreparedVerification prepare(String email) {
        Instant now = Instant.now();
        // One new email per address per minute. Edge/API rate limits should also be
        // enabled in production to prevent requests against many different addresses.
        if (tokens.findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
                email, now.minus(60, ChronoUnit.SECONDS)).isPresent()) {
            return null;
        }

        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);

        EmailVerificationToken token = EmailVerificationToken.builder()
                .email(email)
                .tokenHash(hash(rawToken))
                .createdAt(now)
                .expiresAt(now.plus(20, ChronoUnit.MINUTES))
                .build();
        token = tokens.save(token);

        String link = publicUrl.replaceAll("/+$", "") + "/verify-email#token="
                + java.net.URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject("تأیید نشانی ایمیل سامانه کتابخانه");
        message.setText("برای تأیید نشانی ایمیل، حداکثر تا ۲۰ دقیقه آینده پیوند زیر را باز کنید:\n\n"
                + link + "\n\nکد تأیید شما (در صورت درخواست دستی):\n"
                + rawToken + "\n\nاگر این درخواست از طرف شما نبوده، این پیام را نادیده بگیرید.");
        return new PreparedVerification(token.getId(), message);
    }

    @Transactional
    public void verify(String rawToken) {
        if (rawToken == null || rawToken.length() < 32 || rawToken.length() > 200) {
            throw invalidToken();
        }
        EmailVerificationToken token = tokens.findByTokenHashForUpdate(hash(rawToken))
                .orElseThrow(EmailVerificationService::invalidToken);
        Instant now = Instant.now();
        if (token.getUsedAt() != null || token.getExpiresAt() == null
                || !token.getExpiresAt().isAfter(now)) {
            throw invalidToken();
        }
        token.setUsedAt(now);
        tokens.save(token);
    }

    @Scheduled(cron = "0 25 2 * * *")
    @Transactional
    public void purgeExpiredTokens() {
        tokens.deleteByExpiresAtBefore(Instant.now());
    }

    private static ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.GONE,
                "کد تأیید نامعتبر یا منقضی شده است. درخواست کد تازه بدهید.");
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
