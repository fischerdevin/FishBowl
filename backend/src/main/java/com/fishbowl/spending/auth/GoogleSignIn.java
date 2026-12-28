package com.fishbowl.spending.auth;

import com.fishbowl.spending.auth.GoogleAccounts.Identity;
import com.fishbowl.spending.auth.GoogleAccounts.Refused;
import com.fishbowl.spending.common.AppLinks;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.config.annotation.web.configurers.oauth2.client.OAuth2LoginConfigurer;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Connects Spring Security's OpenID Connect login to Fishbowl accounts. Spring checks the state, nonce, signature,
 * issuer and audience before {@link #user} runs.
 */
@Component
class GoogleSignIn {

    private static final Logger log = LoggerFactory.getLogger(GoogleSignIn.class);
    private static final String REFUSED = "fishbowl_";

    private final GoogleAccounts accounts;
    private final AccountSessions sessions;
    private final AppLinks app;

    GoogleSignIn(GoogleAccounts accounts, AccountSessions sessions, AppLinks app) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.app = app;
    }

    void configure(OAuth2LoginConfigurer<?> login, ClientRegistrationRepository registrations) {
        login.clientRegistrationRepository(registrations)
                .authorizedClientRepository(new ForgetTokens())
                .authorizationEndpoint(endpoint -> endpoint
                        .authorizationRequestResolver(new GoogleFlow.Resolver(registrations))
                        .authorizationRequestRepository(new GoogleFlow.Requests()))
                .redirectionEndpoint(endpoint -> endpoint.baseUri(GoogleConfig.CALLBACK_PATH))
                .userInfoEndpoint(endpoint -> endpoint.oidcUserService(this::user))
                .successHandler(this::succeeded)
                .failureHandler(this::failed);
    }

    private CurrentUser user(OidcUserRequest google) {
        HttpServletRequest request =
                ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        try {
            Identity identity = identity(google.getIdToken());
            GoogleFlow flow = GoogleFlow.of(request);
            return CurrentUser.from(switch (flow.purpose()) {
                case LOG_IN -> accounts.logIn(identity);
                case CONNECT -> connect(signedInUser(flow, request), identity);
                case CONFIRM -> accounts.confirm(signedInUser(flow, request), identity);
            });
        } catch (Refused e) {
            throw new OAuth2AuthenticationException(new OAuth2Error(REFUSED + e.code()));
        }
    }

    private static Identity identity(OidcIdToken token) {
        if (token.getEmail() == null || !Boolean.TRUE.equals(token.getEmailVerified())) {
            throw new Refused("unverified_email");
        }
        return new Identity(token.getSubject(), SecurityConfig.normalizeEmail(token.getEmail()));
    }

    private User connect(long userId, Identity identity) {
        try {
            return accounts.connect(userId, identity);
        } catch (DataIntegrityViolationException e) {
            // Another account connected this Google account after the check for it.
            throw new Refused("connected_elsewhere");
        }
    }

    /** The session must still belong to the user who left for Google, and not have been signed out since. */
    private long signedInUser(GoogleFlow flow, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (session == null || sessions.isEnded(session) || current == null
                || !(current.getPrincipal() instanceof CurrentUser user) || !user.id().equals(flow.userId())) {
            throw new Refused("failed");
        }
        return user.id();
    }

    private void succeeded(HttpServletRequest request, HttpServletResponse response, Authentication user)
            throws IOException {
        AccountSessions.confirmed(request.getSession());
        GoogleFlow flow = GoogleFlow.of(request);
        response.sendRedirect(app.to(switch (flow.purpose()) {
            case LOG_IN -> flow.returnTo();
            case CONNECT -> "/settings?google=connected";
            case CONFIRM -> "/settings?google=confirmed";
        }));
    }

    private void failed(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        String error = exception instanceof OAuth2AuthenticationException e ? e.getError().getErrorCode() : "unknown";
        String code;
        if (error.startsWith(REFUSED)) {
            code = error.substring(REFUSED.length());
        } else if (OAuth2ErrorCodes.ACCESS_DENIED.equals(error)) {
            code = "cancelled";
        } else {
            // Only the code, and only its plain characters, since it can come from the address of the callback.
            log.warn("Google sign-in failed: {}", error.replaceAll("[^\\w.-]", "?"));
            code = "failed";
        }
        GoogleFlow flow = GoogleFlow.of(request);
        response.sendRedirect(app.to(flow.purpose() == GoogleFlow.Purpose.LOG_IN
                ? "/login?google=" + code + "&returnTo=" + URLEncoder.encode(flow.returnTo(), StandardCharsets.UTF_8)
                : "/settings?google=" + code));
    }

    /** Google is only asked who someone is, so its access tokens are thrown away. */
    private static class ForgetTokens implements OAuth2AuthorizedClientRepository {

        @Override
        public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
                String registrationId, Authentication principal, HttpServletRequest request) {
            return null;
        }

        @Override
        public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication principal,
                HttpServletRequest request, HttpServletResponse response) {
        }

        @Override
        public void removeAuthorizedClient(String registrationId, Authentication principal,
                HttpServletRequest request, HttpServletResponse response) {
        }
    }
}
