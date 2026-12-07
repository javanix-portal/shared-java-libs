package com.javanix.portal.identity.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;

class BackchannelLogoutFilterTests {

    static final String ISSUER = "https://idp.example.com";
    static final String CLIENT = "rwx";
    static RSAKey key;
    static RSAKey foreignKey;

    @SuppressWarnings("unchecked")
    final FindByIndexNameSessionRepository<Session> sessions = mock(FindByIndexNameSessionRepository.class);
    final BackchannelLogoutFilter filter;

    BackchannelLogoutFilterTests() throws Exception {
        var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
                .jwtProcessorCustomizer(BackchannelLogoutFilter::acceptLogoutTokenType).build();
        decoder.setJwtValidator(BackchannelLogoutFilter.validator(ISSUER));
        filter = new BackchannelLogoutFilter(decoder, CLIENT, sessions);
    }

    @BeforeAll
    static void keys() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("k").generate();
        foreignKey = new RSAKeyGenerator(2048).keyID("k").generate();
    }

    static String token(RSAKey signWith, Consumer<JWTClaimsSet.Builder> tweak) throws Exception {
        var now = new Date();
        var claims = new JWTClaimsSet.Builder().issuer(ISSUER).audience(CLIENT).subject("sub-1").issueTime(now)
                .expirationTime(new Date(now.getTime() + 120_000)).jwtID(UUID.randomUUID().toString())
                .claim("events", Map.of(BackchannelLogoutFilter.EVENT, Map.of()));
        tweak.accept(claims);
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k").type(new JOSEObjectType("logout+jwt")).build(),
                claims.build());
        jwt.sign(new RSASSASigner(signWith));
        return jwt.serialize();
    }

    MockHttpServletResponse post(String logoutToken) throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/oidc/backchannel-logout");
        if (logoutToken != null) {
            request.setParameter("logout_token", logoutToken);
        }
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void endsEverySessionOfTheSubject() throws Exception {
        when(sessions.findByPrincipalName("sub-1")).thenReturn(Map.of("s1", mock(Session.class), "s2", mock(Session.class)));

        var response = post(token(key, c -> { }));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        verify(sessions).deleteById("s1");
        verify(sessions).deleteById("s2");
    }

    @Test
    void aSubjectWithoutSessionsIsASuccess() throws Exception {
        when(sessions.findByPrincipalName("sub-1")).thenReturn(Map.of());
        assertThat(post(token(key, c -> { })).getStatus()).isEqualTo(200);
        verify(sessions, never()).deleteById(anyString());
    }

    @Test
    void rejectsATokenThatIsNotAValidLogoutToken() throws Exception {
        var bad = new String[] {
                token(foreignKey, c -> { }),                                           // wrong signature
                token(key, c -> c.issuer("https://evil.example.com")),                 // wrong issuer
                token(key, c -> c.audience("skills")),                                 // another client
                token(key, c -> c.claim("events", Map.of("x", Map.of()))),             // no logout event
                token(key, c -> c.claim("nonce", "n")),                                // an ID token, not a logout token
                token(key, c -> c.subject(null)),                                      // no subject
                token(key, c -> c.jwtID(null)),                                        // no jti
                token(key, c -> c.expirationTime(new Date(System.currentTimeMillis() - 600_000))), // expired
                "not-a-jwt", "", null};
        for (var t : bad) {
            assertThat(post(t).getStatus()).as("token %s", t).isEqualTo(400);
        }
        verify(sessions, never()).findByPrincipalName(anyString());
    }

    @Test
    void ignoresOtherRequests() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/auth/oidc/backchannel-logout");
        var chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void readsTheSubjectOfAnIdTokenForTheSessionIndex() throws Exception {
        var idToken = token(key, c -> c.subject("abc-123"));
        assertThat(IdTokenSubject.of(idToken)).isEqualTo("abc-123");
        assertThat(IdTokenSubject.of("garbage")).isNull();
        assertThat(IdTokenSubject.of(null)).isNull();
    }
}
