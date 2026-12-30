package ir.iau.library.service;

import ir.iau.library.dto.MemberProfileDto;
import ir.iau.library.dto.RegisterMemberRequestDto;
import ir.iau.library.entity.MemberAccount;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.MemberAccountRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.repository.StaffAccountRepository;
import ir.iau.library.security.AdminCredentials;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MemberRegistrationService {
    private final PersonRepository people;
    private final MemberAccountRepository accounts;
    private final StaffAccountRepository staffAccounts;
    private final AdminCredentials adminCredentials;
    private final PasswordEncoder passwordEncoder;
    private final ir.iau.library.repository.EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Value("${app.registration.enabled:true}")
    private boolean registrationEnabled;
    @Value("${app.registration.require-verified-email:false}")
    private boolean requireVerifiedEmail;

    @Transactional
    public MemberProfileDto register(RegisterMemberRequestDto request) {
        if (!registrationEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Member registration is not available");
        }
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        String nationalId = request.nationalId().strip();
        // Keep the response generic to avoid account/identity enumeration.
        if (people.existsByEmailIgnoreCase(email)
                || staffAccounts.existsByUsernameIgnoreCase(email) || staffAccounts.existsByEmailIgnoreCase(email)
                || adminCredentials.isBootstrapUsername(email)
                || people.existsByNationalId(nationalId)
                || accounts.existsByUsernameIgnoreCase(email)) {
            throw new IllegalStateException("امکان ثبت‌نام با اطلاعات واردشده وجود ندارد. اگر قبلاً حساب ساخته‌اید، از ورود یا بازیابی رمز استفاده کنید.");
        }
        Instant now = Instant.now();
        if (requireVerifiedEmail
                && !emailVerificationTokenRepository.existsByEmailIgnoreCaseAndUsedAtAfterAndExpiresAtAfter(
                        email, now.minusSeconds(20 * 60), now)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Email verification is required before registration");
        }
        Person person = Person.builder()
                .firstName(request.firstName().strip())
                .lastName(request.lastName().strip())
                .email(email)
                .nationalId(nationalId)
                .phone(request.phone() == null ? null : request.phone().strip())
                .membershipDate(LocalDate.now())
                .membershipType("STANDARD")
                .active(true)
                .build();
        person = people.saveAndFlush(person);

        MemberAccount account = new MemberAccount();
        account.setUsername(email);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setPerson(person);
        accounts.save(account);
        // Consume all verification proofs only after account creation succeeds;
        // the surrounding transaction keeps registration and token consumption atomic.
        emailVerificationTokenRepository.deleteByEmailIgnoreCase(email);
        return MemberProfileDto.from(person);
    }
}
