package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.AppLinks;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * Why someone was sent to Google, and where they go afterwards. It travels with Spring Security's own record of the
 * request, so a callback always gets the purpose it was started for, even with several tabs open.
 */
record GoogleFlow(Purpose purpose, Long userId, String returnTo) {

    enum Purpose {
        LOG_IN,
        /** Connect Google to the signed-in account. */
        CONNECT,
        /** Prove again who is using the session. */
        CONFIRM
    }

    private static final String ATTRIBUTE = "fishbowl.google";
    private static final String NEXT_PURPOSE = "fishbowl.googlePurpose";

    /** Applies to the session's next trip to Google. Only set from POST requests, so another site can't start one. */
    static void prepare(HttpSession session, Purpose purpose) {
        session.setAttribute(NEXT_PURPOSE, purpose);
    }

    /** The flow that a callback belongs to. */
    static GoogleFlow of(HttpServletRequest callback) {
        return callback.getAttribute(ATTRIBUTE) instanceof GoogleFlow flow
                ? flow
                : new GoogleFlow(Purpose.LOG_IN, null, "/");
    }

    private static GoogleFlow start(HttpServletRequest request) {
        String returnTo = AppLinks.localPage(request.getParameter("returnTo"));
        HttpSession session = request.getSession(false);
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (session != null && session.getAttribute(NEXT_PURPOSE) instanceof Purpose purpose) {
            session.removeAttribute(NEXT_PURPOSE);
            if (current != null && current.getPrincipal() instanceof CurrentUser user) {
                return new GoogleFlow(purpose, user.id(), returnTo);
            }
        }
        return new GoogleFlow(Purpose.LOG_IN, null, returnTo);
    }

    /** Adds the flow to each request to Google. */
    static class Resolver implements OAuth2AuthorizationRequestResolver {

        private final OAuth2AuthorizationRequestResolver standard;

        Resolver(ClientRegistrationRepository registrations) {
            this.standard = new DefaultOAuth2AuthorizationRequestResolver(registrations, GoogleConfig.START_PATH);
        }

        @Override
        public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
            return withFlow(standard.resolve(request), request);
        }

        @Override
        public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
            return withFlow(standard.resolve(request, registrationId), request);
        }

        private static OAuth2AuthorizationRequest withFlow(
                OAuth2AuthorizationRequest authorization, HttpServletRequest request) {
            if (authorization == null) {
                return null;
            }
            GoogleFlow flow = start(request);
            return OAuth2AuthorizationRequest.from(authorization)
                    .attributes(attributes -> attributes.put(ATTRIBUTE, flow))
                    // Always ask which account, so that nothing is connected or signed in to without a choice.
                    .additionalParameters(Map.of("prompt", "select_account"))
                    .build();
        }
    }

    /** Spring Security's session storage, which also hands the flow to the callback request. */
    static class Requests implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

        private final AuthorizationRequestRepository<OAuth2AuthorizationRequest> session =
                new HttpSessionOAuth2AuthorizationRequestRepository();

        @Override
        public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
            return session.loadAuthorizationRequest(request);
        }

        @Override
        public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorization, HttpServletRequest request,
                HttpServletResponse response) {
            session.saveAuthorizationRequest(authorization, request, response);
        }

        @Override
        public OAuth2AuthorizationRequest removeAuthorizationRequest(
                HttpServletRequest request, HttpServletResponse response) {
            OAuth2AuthorizationRequest authorization = session.removeAuthorizationRequest(request, response);
            if (authorization != null) {
                request.setAttribute(ATTRIBUTE, authorization.getAttribute(ATTRIBUTE));
            }
            return authorization;
        }
    }
}
