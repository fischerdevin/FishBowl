package com.fishbowl.spending.auth;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.session.HttpSessionEventPublisher;

/**
 * Session-cookie authentication for the React app. The session cookie is HttpOnly, so page scripts
 * never see it; writes also need the CSRF token that {@code csrf.spa()} puts in a readable cookie.
 */
@Configuration
public class SecurityConfig {

    static final String LOGIN_PATH = "/api/auth/login";
    /** A username or an email address. */
    static final String LOGIN_PARAMETER = "login";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SessionRegistry sessions, AuthLimits limits,
            UserRepository users, GoogleSignIn googleSignIn, ObjectProvider<ClientRegistrationRepository> google)
            throws Exception {
        ClientRegistrationRepository googleRegistration = google.getIfAvailable();
        if (googleRegistration != null) {
            http.oauth2Login(login -> googleSignIn.configure(login, googleRegistration));
        }
        return http
                .csrf(CsrfConfigurer::spa)
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/auth/register", LOGIN_PATH, "/api/auth/options",
                                "/api/auth/password-reset", "/api/auth/password-reset/confirm",
                                "/api/auth/email/confirm", "/error").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new LoginRateLimitFilter(limits, users), UsernamePasswordAuthenticationFilter.class)
                .formLogin(form -> form
                        .loginProcessingUrl(LOGIN_PATH)
                        .usernameParameter(LOGIN_PARAMETER)
                        .successHandler((request, response, auth) -> {
                            limits.passwordAccepted(((CurrentUser) auth.getPrincipal()).email(), request.getRemoteAddr());
                            // A reset ends the account's sessions, but could miss one that is only starting now.
                            if (!passwordIsCurrent(users, (CurrentUser) auth.getPrincipal())) {
                                request.getSession().invalidate();
                                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                                return;
                            }
                            AccountSessions.confirmed(request.getSession());
                            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                        })
                        .failureHandler((request, response, exception) ->
                                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED)))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                // No limit on sessions, but keeping track of them lets a password change end the others.
                .sessionManagement(management -> management
                        .maximumSessions(-1)
                        .sessionRegistry(sessions)
                        .expiredSessionStrategy(event ->
                                event.getResponse().setStatus(HttpServletResponse.SC_UNAUTHORIZED)))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    /** Tells the registry when a session ends or gets a new id. */
    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return login -> users.findByLogin(login)
                // Someone who only uses Google has no password to check, so answer as if there were no account.
                .filter(user -> user.getPasswordHash() != null)
                .map(CurrentUser::from)
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
    }

    private static boolean passwordIsCurrent(UserRepository users, CurrentUser user) {
        return users.findById(user.id())
                .map(saved -> Objects.equals(saved.getPasswordHash(), user.passwordHash())).orElse(false);
    }

    static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
