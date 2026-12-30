package ir.iau.library.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.test.util.ReflectionTestUtils;

class AuthRateLimitFilterTest {
    @Test
    void throttlesLoginByRemoteAddressAndDoesNotTrustForwardedIpHeader() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(), 1, Duration.ofHours(1), 1, Duration.ofHours(1), 1, Duration.ofMinutes(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        var firstRequest = request("/api/auth/login");
        firstRequest.addHeader("X-Forwarded-For", "198.51.100.1");
        filter.doFilter(firstRequest, new MockHttpServletResponse(), chain);

        var blockedResponse = new MockHttpServletResponse();
        var secondRequest = request("/api/auth/login");
        secondRequest.addHeader("X-Forwarded-For", "203.0.113.9");
        filter.doFilter(secondRequest, blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
        assertThat(blockedResponse.getHeader("Retry-After")).isNotBlank();
    }

    @Test
    void limitsPasswordRecoverySeparatelyFromLogin() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(), 1, Duration.ofHours(1), 1, Duration.ofHours(1), 1, Duration.ofMinutes(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        filter.doFilter(request("/api/auth/forgot-password"), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/forgot-password"), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
    }

    @Test
    void throttlesInvalidDeviceHeartbeatCredentialsBeforeDatabaseWork() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(), 10, Duration.ofHours(1), 10, Duration.ofHours(1), 1, Duration.ofMinutes(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        filter.doFilter(request("/api/device-inputs/42/heartbeat"), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/device-inputs/42/heartbeat"), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
        assertThat(blockedResponse.getHeader("Retry-After")).isNotBlank();
    }

    @Test
    void throttlesPhoneScanSubmissionAttemptsBeforeSessionAndDeviceLookups() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(), 10, Duration.ofHours(1), 10, Duration.ofHours(1), 1, Duration.ofMinutes(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();
        String firstPath = "/api/phone-scanner/sessions/3b241101-e2bb-4255-8caf-4136c566a962/scans";
        String rotatedSessionIdPath = "/api/phone-scanner/sessions/cc23fb83-25bd-4249-b1c2-419e0f461ea2/scans";

        filter.doFilter(request(firstPath), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request(rotatedSessionIdPath), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
        assertThat(blockedResponse.getHeader("Retry-After")).isNotBlank();
    }

    @Test
    void throttlesEmailVerificationSeparatelyFromPasswordRecovery() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(),
                10, Duration.ofHours(1), 10, Duration.ofHours(1), 10, Duration.ofMinutes(1));
        ReflectionTestUtils.setField(filter, "emailVerificationLimit", 1);
        ReflectionTestUtils.setField(filter, "emailVerificationWindow", Duration.ofHours(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        filter.doFilter(request("/api/auth/email-verification/request"), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/email-verification/request"), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
        assertThat(blockedResponse.getHeader("Retry-After")).isNotBlank();

        // Separate endpoint scopes do not exhaust password-reset redemption.
        var resetResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/reset-password"), resetResponse, chain);
        assertThat(resetResponse.getStatus()).isNotEqualTo(429);
    }

    @Test
    void throttlesPublicStaffInvitationAcceptance() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(),
                10, Duration.ofHours(1), 10, Duration.ofHours(1), 10, Duration.ofMinutes(1));
        ReflectionTestUtils.setField(filter, "emailVerificationLimit", 1);
        ReflectionTestUtils.setField(filter, "emailVerificationWindow", Duration.ofHours(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        filter.doFilter(request("/api/auth/staff-invitations/accept"), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/staff-invitations/accept"), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
        assertThat(blockedResponse.getHeader("Retry-After")).isNotBlank();
    }

    @Test
    void throttlesRegistrationSeparatelyWithOwnLimit() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(), 10, Duration.ofHours(1), 10, Duration.ofHours(1), 10, Duration.ofMinutes(1));
        ReflectionTestUtils.setField(filter, "registrationLimit", 1);
        ReflectionTestUtils.setField(filter, "registrationWindow", Duration.ofHours(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        filter.doFilter(request("/api/auth/register"), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/register"), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
        assertThat(blockedResponse.getHeader("Retry-After")).isNotBlank();
    }

    @Test
    void throttlesPasswordResetRedemptionSeparatelyFromForgotPassword() throws Exception {
        var filter = new AuthRateLimitFilter(JsonMapper.builder().findAndAddModules().build(), 10, Duration.ofHours(1), 1, Duration.ofHours(1), 10, Duration.ofMinutes(1));
        AtomicInteger passed = new AtomicInteger();
        FilterChain chain = (request, response) -> passed.incrementAndGet();

        filter.doFilter(request("/api/auth/reset-password"), new MockHttpServletResponse(), chain);
        var blockedResponse = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/reset-password"), blockedResponse, chain);

        assertThat(passed).hasValue(1);
        assertThat(blockedResponse.getStatus()).isEqualTo(429);
    }

    private MockHttpServletRequest request(String path) {
        var request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr("192.0.2.10");
        return request;
    }
}
