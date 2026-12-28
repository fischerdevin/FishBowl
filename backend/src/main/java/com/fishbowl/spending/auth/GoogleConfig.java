package com.fishbowl.spending.auth;

import com.fishbowl.spending.common.AppLinks;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.util.StringUtils;

/** Google sign-in is offered only when both of its credentials are set. */
@Configuration
class GoogleConfig {

    static final String START_PATH = "/api/auth/oauth2";
    static final String CALLBACK_PATH = START_PATH + "/callback/google";

    @Bean
    @Conditional(CredentialsSet.class)
    ClientRegistrationRepository googleRegistration(AppLinks app,
            @Value("${fishbowl.google.client-id}") String clientId,
            @Value("${fishbowl.google.client-secret}") String clientSecret) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(clientId.strip())
                .clientSecret(clientSecret.strip())
                // The web app's address, because browsers reach the API through it.
                .redirectUri(app.to(CALLBACK_PATH))
                .scope("openid", "email")
                .build());
    }

    static class CredentialsSet implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return StringUtils.hasText(context.getEnvironment().getProperty("fishbowl.google.client-id"))
                    && StringUtils.hasText(context.getEnvironment().getProperty("fishbowl.google.client-secret"));
        }
    }
}
