package ir.iau.library.service;

import ir.iau.library.dto.AcceptStaffInvitationRequest;
import ir.iau.library.dto.CreateStaffAccountRequest;
import ir.iau.library.dto.InviteStaffRequest;
import ir.iau.library.dto.StaffAccountDto;
import ir.iau.library.entity.StaffInvitation;
import ir.iau.library.entity.StaffRole;
import ir.iau.library.repository.StaffInvitationRepository;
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
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class StaffInvitationService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String GENERIC_RESPONSE =
            "در صورت معتبر بودن نشانی، دعوت‌نامه برای آن ارسال می‌شود.";

    private final StaffInvitationRepository invitations;
    private final StaffAccountService staffAccounts;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final TransactionTemplate transactionTemplate;

    @Value("${app.password-reset.public-url:}")
    private String publicUrl;

    @Value("${spring.mail.from:}")
    private String fromAddress;

    @Value("${spring.mail.host:}")
    private String mailHost;

    public String invite(InviteStaffRequest request) {
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (sender == null || isBlank(publicUrl) || isBlank(fromAddress) || isBlank(mailHost)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Staff invitation email delivery is not configured");
        }

        String email = request.email().strip().toLowerCase(Locale.ROOT);
        StaffRole role = request.role();
        PreparedInvitation prepared = transactionTemplate.execute(status -> prepare(email, role));
        if (prepared == null) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "An invitation was recently sent to this address");
        }

        try {
            sender.send(prepared.message());
        } catch (RuntimeException ignoredDeliveryFailure) {
            try {
                transactionTemplate.executeWithoutResult(status ->
                        invitations.deleteById(prepared.invitationId()));
            } catch (RuntimeException cleanupFailure) {
                // Never log or expose the raw capability; expiration cleanup is the fallback.
            }
            // Do not propagate provider exceptions: they may retain the failed mail body and raw token.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Staff invitation could not be delivered. Check the mail provider configuration.");
        }

        try {
            transactionTemplate.executeWithoutResult(status ->
                    invitations.deleteByEmailIgnoreCaseAndAcceptedAtIsNullAndIdNot(
                            email, prepared.invitationId()));
        } catch (RuntimeException cleanupFailure) {
            // Delivery already succeeded. Keep the new capability usable; stale invites
            // are still bounded by expiry and the scheduled cleanup job.
        }
        return GENERIC_RESPONSE;
    }

    private record PreparedInvitation(Long invitationId, SimpleMailMessage message) { }

    private PreparedInvitation prepare(String email, StaffRole role) {
        Instant now = Instant.now();
        if (invitations.findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
                email, now.minus(60, ChronoUnit.SECONDS)).isPresent()) {
            return null;
        }

        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);

        StaffInvitation invitation = StaffInvitation.builder()
                .email(email)
                .role(role.name())
                .tokenHash(hash(rawToken))
                .createdAt(now)
                .expiresAt(now.plus(48, ChronoUnit.HOURS))
                .build();
        invitation = invitations.save(invitation);

        String link = publicUrl.replaceAll("/+$", "") + "/accept-invitation#token="
                + java.net.URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject("دعوت همکاری در سامانه کتابخانه");
        message.setText("برای ساخت حساب کارکنان، حداکثر تا ۴۸ ساعت آینده پیوند زیر را باز کنید:\n\n"
                + link + "\n\nاگر این دعوت را انتظار نداشتید، این پیام را نادیده بگیرید.");
        return new PreparedInvitation(invitation.getId(), message);
    }

    @Transactional
    public StaffAccountDto accept(AcceptStaffInvitationRequest request) {
        String rawToken = request.token().strip();
        if (rawToken.length() < 32 || rawToken.length() > 200) {
            throw invalidInvitation();
        }

        StaffInvitation invitation = invitations.findByTokenHashForUpdate(hash(rawToken))
                .orElseThrow(StaffInvitationService::invalidInvitation);
        Instant now = Instant.now();
        if (invitation.getAcceptedAt() != null || invitation.getExpiresAt() == null
                || !invitation.getExpiresAt().isAfter(now)) {
            throw invalidInvitation();
        }

        final StaffRole role;
        try {
            role = StaffRole.valueOf(invitation.getRole());
        } catch (IllegalArgumentException invalidRole) {
            throw new ResponseStatusException(HttpStatus.GONE, "Staff invitation is no longer valid");
        }

        // Account creation and invitation consumption share this transaction. A duplicate
        // username/email or persistence error rolls back both and leaves the invite usable.
        StaffAccountDto account = staffAccounts.create(new CreateStaffAccountRequest(
                request.username(), request.displayName(), invitation.getEmail(), request.password(), role));
        invitation.setAcceptedAt(now);
        invitations.save(invitation);
        return account;
    }

    @Scheduled(cron = "0 35 2 * * *")
    @Transactional
    public void purgeExpiredInvitations() {
        invitations.deleteByExpiresAtBefore(Instant.now());
    }

    private static ResponseStatusException invalidInvitation() {
        return new ResponseStatusException(HttpStatus.GONE,
                "دعوت‌نامه نامعتبر، منقضی یا قبلاً استفاده شده است.");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
