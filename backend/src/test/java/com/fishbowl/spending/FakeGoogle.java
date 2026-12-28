package com.fishbowl.spending;

import com.fishbowl.spending.common.AppLinks;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Stands in for Google over real HTTP on this computer, so that Spring Security does all its own checks: the token
 * exchange, PKCE, and the ID token's signature, issuer, audience and nonce.
 */
class FakeGoogle implements AutoCloseable {

    private static final String CLIENT_ID = "test-client";
    private static final String CLIENT_SECRET = "test-secret";

    private record Approval(String challenge, String redirectUri, JWTClaimsSet claims) {
    }

    private final Map<String, Approval> approvals = new ConcurrentHashMap<>();
    private final RSAKey key;
    private final HttpServer server;
    private final String url;

    FakeGoogle() throws IOException, JOSEException {
        key = new RSAKeyGenerator(2048).keyID("test").generate();
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        url = "http://localhost:" + server.getAddress().getPort();
        server.createContext("/authorize", this::choosePage);
        server.createContext("/approve", this::approveFromPage);
        server.createContext("/token", this::token);
        server.createContext("/keys", exchange ->
                respond(exchange, 200, "application/json", new JWKSet(key.toPublicJWK()).toString()));
        server.start();
    }

    ClientRegistration registration(AppLinks app) {
        return CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(CLIENT_ID).clientSecret(CLIENT_SECRET)
                .redirectUri(app.to("/api/auth/oauth2/callback/google"))
                .scope("openid", "email")
                .authorizationUri(url + "/authorize").tokenUri(url + "/token").jwkSetUri(url + "/keys").issuerUri(url)
                .build();
    }

    /** Chooses an account on Google's page, and returns the address Google sends the browser back to. */
    String approve(String authorizationUrl, String subject, String email, boolean verified) {
        MultiValueMap<String, String> request =
                UriComponentsBuilder.fromUriString(authorizationUrl).build(true).getQueryParams();
        return approve(request, url, subject, email, verified);
    }

    /** The same, with an ID token from someone who isn't Google. */
    String approveFromWrongIssuer(String authorizationUrl, String subject, String email) {
        return approve(UriComponentsBuilder.fromUriString(authorizationUrl).build(true).getQueryParams(),
                "https://not-google.example", subject, email, true);
    }

    private String approve(MultiValueMap<String, String> request, String issuer, String subject, String email,
            boolean verified) {
        Instant now = Instant.now();
        String code = UUID.randomUUID().toString();
        String redirectUri = decode(request.getFirst("redirect_uri"));
        approvals.put(code, new Approval(request.getFirst("code_challenge"), redirectUri, new JWTClaimsSet.Builder()
                .issuer(issuer).audience(CLIENT_ID).subject(subject)
                .claim("email", email).claim("email_verified", verified)
                .claim("nonce", decode(request.getFirst("nonce")))
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)))
                .build()));
        return redirectUri + "?code=" + code + "&state=" + request.getFirst("state");
    }

    private void token(HttpExchange exchange) throws IOException {
        MultiValueMap<String, String> form = query(
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        String client = "Basic " + Base64.getEncoder().encodeToString(
                (CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
        Approval approval = approvals.remove(form.getFirst("code"));
        if (approval == null || !client.equals(exchange.getRequestHeaders().getFirst("Authorization"))
                || !approval.redirectUri().equals(decode(form.getFirst("redirect_uri")))
                || !approval.challenge().equals(challenge(form.getFirst("code_verifier")))) {
            respond(exchange, 400, "application/json", "{\"error\":\"invalid_grant\"}");
            return;
        }
        try {
            SignedJWT token = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), approval.claims());
            token.sign(new RSASSASigner(key));
            respond(exchange, 200, "application/json", """
                    {"access_token":"unused","token_type":"Bearer","expires_in":300,"id_token":"%s"}
                    """.formatted(token.serialize()));
        } catch (JOSEException e) {
            throw new IOException(e);
        }
    }

    /** A page for trying the app by hand. */
    private void choosePage(HttpExchange exchange) throws IOException {
        respond(exchange, 200, "text/html", """
                <!doctype html><title>Fake Google</title><h1>Fake Google</h1>
                <form action="/approve">
                  <input type="hidden" name="request" value="%s">
                  <p><label>Google id <input name="subject" value="1001"></label>
                  <p><label>Email <input name="email" value="ana@example.com"></label>
                  <p><label><input type="checkbox" name="verified" checked> Verified</label>
                  <p><button>Continue</button> <button name="cancel" value="1">Cancel</button>
                </form>
                """.formatted(HtmlUtils.htmlEscape(exchange.getRequestURI().getRawQuery())));
    }

    private void approveFromPage(HttpExchange exchange) throws IOException {
        MultiValueMap<String, String> form = query(exchange.getRequestURI().getRawQuery());
        MultiValueMap<String, String> request = query(decode(form.getFirst("request")));
        String destination = form.containsKey("cancel")
                ? decode(request.getFirst("redirect_uri")) + "?error=access_denied&state=" + request.getFirst("state")
                : approve(request, url, decode(form.getFirst("subject")), decode(form.getFirst("email")),
                        form.containsKey("verified"));
        exchange.getResponseHeaders().set("Location", destination);
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }

    private static MultiValueMap<String, String> query(String query) {
        return UriComponentsBuilder.newInstance().query(query.replace("+", "%20")).build(true).getQueryParams();
    }

    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String challenge(String verifier) throws IOException {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static void respond(HttpExchange exchange, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    @TestConfiguration
    static class Config {

        @Bean
        FakeGoogle fakeGoogle() throws IOException, JOSEException {
            return new FakeGoogle();
        }

        @Bean
        ClientRegistrationRepository fakeGoogleRegistration(FakeGoogle google, AppLinks app) {
            return new InMemoryClientRegistrationRepository(google.registration(app));
        }
    }
}
