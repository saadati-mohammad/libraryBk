package ir.iau.library.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.iau.library.dto.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.cors.CorsConfigurationSource;

import java.io.IOException;

/**
 * Default-deny security for the API.
 *
 * <p>Stateless JWT: no HTTP session, no CSRF token (the API is consumed by a bearer-token
 * SPA, not cookie-based browsers). Everything under {@code /api/**} requires authentication
 * except the login endpoint. The SPA shell, static assets, and the health/actuator and
 * OpenAPI endpoints stay public so the app can serve and be monitored.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final AuthRateLimitFilter authRateLimitFilter;
    private final CorsConfigurationSource corsConfigurationSource;
    private final ObjectMapper objectMapper;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            AuthRateLimitFilter authRateLimitFilter,
            CorsConfigurationSource corsConfigurationSource,
            ObjectMapper objectMapper) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authRateLimitFilter = authRateLimitFilter;
        this.corsConfigurationSource = corsConfigurationSource;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @org.springframework.beans.factory.annotation.Value("${app.security.admin.password:}")
    private String adminPassword;

    @org.springframework.beans.factory.annotation.Value("${spring.profiles.active:}")
    private String activeProfile;

    @jakarta.annotation.PostConstruct
    public void validateSecurityConfig() {
        if (activeProfile != null && activeProfile.contains("production")) {
            if (adminPassword == null || adminPassword.isBlank() || "admin".equals(adminPassword)) {
                throw new IllegalStateException("APP_ADMIN_PASSWORD must be set to a strong value in production");
            }
        }
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    /** The auth throttle belongs only in Spring Security, not the container's outer servlet chain. */
    @Bean
    public FilterRegistrationBean<AuthRateLimitFilter> authRateLimitServletRegistration(
            AuthRateLimitFilter filter) {
        FilterRegistrationBean<AuthRateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                // Stateless bearer-token API: CSRF protection is not applicable.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentTypeOptions(cto -> {})
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(ref -> ref.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000))
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; frame-ancestors 'none'; object-src 'none'; base-uri 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self' https: wss:"))
                )
                .authorizeHttpRequests(auth -> auth
                        // Allow CORS preflight through unauthenticated.
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Phone scanner uses a random, short-lived, per-session capability token.
                        // It cannot access any other API resource through this public route.
                        .requestMatchers("/api/phone-scanner/**").permitAll()
                        // A registered device can only update its last-seen timestamp with its device token.
                        .requestMatchers(HttpMethod.POST, "/api/device-inputs/*/heartbeat").permitAll()
                        // Login and account creation are public authentication operations.
                        .requestMatchers("/api/auth/login", "/api/auth/register",
                                "/api/auth/forgot-password", "/api/auth/reset-password",
                                "/api/auth/email-verification/**", "/api/auth/staff-invitations/accept").permitAll()
                        // The public catalog is read-only and exposes a restricted DTO.
                        .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                        // Operational / documentation endpoints.
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // WebSocket handshake (STOMP CONNECT carries its own identity).
                        .requestMatchers("/ws-chat/**").permitAll()
                        // Member-owned security and communication preferences are never addressable by another role.
                        .requestMatchers("/api/auth/2fa/**", "/api/notifications/preferences/**").hasRole("MEMBER")
                        .requestMatchers("/api/account/**").hasRole("MEMBER")
                        .requestMatchers("/api/input-policies/**").hasAnyRole("ADMIN", "LIBRARIAN")
                        // Catalog copy batches/labels and cash-drawer workflows are exposed to staff with matching UI capabilities.
                        .requestMatchers("/api/admin/batch/**", "/api/admin/cash-fund/**").hasAnyRole("ADMIN", "LIBRARIAN")
                        .requestMatchers("/api/membership-plans/**").hasAnyRole("ADMIN", "LIBRARIAN")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // Global storage statistics are operational data, not a member message resource.
                        .requestMatchers("/api/v1/files/stats").hasAnyRole("ADMIN", "LIBRARIAN")
                        // Due-date corrections and legacy status overrides are privileged, audited operations.
                        .requestMatchers(HttpMethod.POST, "/api/loan/*/due-date").hasRole("ADMIN")
                        .requestMatchers("/api/sync/**").hasRole("ADMIN")
                        // Backfill mutates legacy financial history and is restricted to administrators.
                        .requestMatchers(HttpMethod.POST, "/api/fines/ledger/backfill").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/fines/*/ledger/adjustments",
                                "/api/fines/*/ledger/*/reverse").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/fines/ledger/backfill/preview").hasAnyRole("ADMIN", "LIBRARIAN")
                        .requestMatchers("/api/book/**", "/api/editions/**", "/api/person/**", "/api/persons/**", "/api/loan/**",
                                "/api/reservations/**", "/api/dashboard/**", "/api/excel-import/**",
                                "/api/fines/**", "/api/book-items/**", "/api/items/**", "/api/works/**", "/api/reports/**", "/api/search/**",
                                "/api/history/**", "/api/receipts/**", "/api/import/**", "/api/admin/**",
                                "/api/catalog/**", "/api/sync/**")
                                .hasAnyRole("ADMIN", "LIBRARIAN")
                        // Everything else under the API requires a valid token.
                        .requestMatchers("/api/**").authenticated()
                        // Non-API routes (SPA shell, static assets, forwarded errors) are public.
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(this::writeUnauthorized)
                        .accessDeniedHandler((request, response, denied) ->
                                writeJson(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden")))
                .addFilterBefore(authRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private void writeUnauthorized(jakarta.servlet.http.HttpServletRequest request,
                                   HttpServletResponse response,
                                   org.springframework.security.core.AuthenticationException ex) throws IOException {
        writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required");
    }

    private void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(message));
    }
}
