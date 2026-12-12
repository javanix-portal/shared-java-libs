package com.javanix.portal.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.javanix.portal.identity.autoconfigure.IdpAccountClient;
import com.javanix.portal.identity.testapp.IntegrationTest;
import com.javanix.portal.identity.testapp.Sessions;
import com.javanix.portal.testkit.Api;
import com.javanix.portal.testkit.OidcStub;
import jakarta.servlet.http.Cookie;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.MapSessionRepository;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** {@code POST /account/delete} through the whole security chain, with the IdP call replaced by a mock server. */
@IntegrationTest
@Import(AccountDeleteTests.MockIdp.class)
@ExtendWith(OutputCaptureExtension.class)
class AccountDeleteTests {

    static final String TOKEN = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ4In0.signature-value";

    @TestConfiguration(proxyBeanMethods = false)
    static class MockIdp {

        static final RestClient.Builder BUILDER = RestClient.builder();
        static final MockRestServiceServer SERVER = MockRestServiceServer.bindTo(BUILDER).build();

        @Bean
        IdpAccountClient idpAccountClient(IdpProperties idp) {
            return new IdpAccountClient(BUILDER.build(), idp.issuer(), idp.clientId(), idp.clientSecret());
        }
    }

    @Autowired Api api;
    @Autowired MapSessionRepository sessions;
    @Autowired IdpProperties idpProperties;

    @BeforeEach
    void reset() {
        MockIdp.SERVER.reset();
    }

    private Cookie signedIn(UUID id, String idToken) {
        var session = sessions.createSession();
        var principal = new UserPrincipal(id, idToken);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities())));
        sessions.save(session);
        return new Cookie("SESSION", Base64.getEncoder().encodeToString(session.getId().getBytes(StandardCharsets.UTF_8)));
    }

    private void expectErase(org.springframework.test.web.client.ResponseCreator answer) {
        var basic = "Basic " + Base64.getEncoder().encodeToString(
                (OidcStub.CLIENT_ID + ":" + OidcStub.CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
        MockIdp.SERVER.expect(requestTo(idpProperties.issuer() + "/account/erase"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", basic))
                .andExpect(content().string("id_token_hint=" + TOKEN))
                .andRespond(answer);
    }

    @Test
    void passesTheIdpRedirectThroughAndKeepsTheSession(CapturedOutput output) {
        var user = signedIn(UUID.randomUUID(), TOKEN);
        expectErase(withSuccess("{\"redirect\":\"https://apps.example.com/bye\"}", MediaType.APPLICATION_JSON));

        var res = api.withCookie(user).post("/account/delete").expect(200);

        MockIdp.SERVER.verify();
        assertThat(res.header("Content-Type")).startsWith("application/json");
        assertThat(res.header("Cache-Control")).isEqualTo("no-store");
        assertThat(res.<String>json("$.redirect")).isEqualTo("https://apps.example.com/bye");
        assertThat(output.getAll()).doesNotContain(TOKEN).doesNotContain(OidcStub.CLIENT_SECRET);
        // the IdP's back-channel notice ends it, not this call
        api.withCookie(user).get("/api/v1/me").expect(200);
    }

    @Test
    void aNullRedirectIsPassedOn() {
        var user = signedIn(UUID.randomUUID(), TOKEN);
        expectErase(withSuccess("{\"redirect\":null}", MediaType.APPLICATION_JSON));

        var res = api.withCookie(user).post("/account/delete").expect(200);

        assertThat(res.body()).contains("\"redirect\":null");
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 500, 503})
    void anIdpErrorIs502AndNothingChanges(int status, CapturedOutput output) {
        var user = signedIn(UUID.randomUUID(), TOKEN);
        expectErase(withStatus(HttpStatus.valueOf(status)).body("{\"detail\":\"body-of-the-idp\"}"));

        var res = api.withCookie(user).post("/account/delete").expect(502);

        assertThat(res.<String>json("$.error")).isEqualTo("idp_unreachable");
        assertThat(res.header("Cache-Control")).isEqualTo("no-store");
        assertThat(output.getAll()).doesNotContain(TOKEN).doesNotContain(OidcStub.CLIENT_SECRET)
                .doesNotContain("body-of-the-idp");
        api.withCookie(user).get("/api/v1/me").expect(200);
    }

    @Test
    void aTimeoutIs502AndTheUserCanRetry(CapturedOutput output) {
        var user = signedIn(UUID.randomUUID(), TOKEN);
        expectErase(request -> {
            throw new SocketTimeoutException("Read timed out " + TOKEN);
        });

        api.withCookie(user).post("/account/delete").expect(502);
        assertThat(output.getAll()).doesNotContain(TOKEN).doesNotContain(OidcStub.CLIENT_SECRET);

        MockIdp.SERVER.reset();
        expectErase(withSuccess("{\"redirect\":null}", MediaType.APPLICATION_JSON));
        api.withCookie(user).post("/account/delete").expect(200);
    }

    @Test
    void withoutTheCsrfHeaderIs403AndTheIdpIsNotCalled() {
        var user = signedIn(UUID.randomUUID(), TOKEN);

        api.withCookie(user).noCsrf().post("/account/delete").expectProblem(403, "csrf");

        MockIdp.SERVER.verify();
    }

    @Test
    void anonymousIs401AndTheIdpIsNotCalled() {
        api.post("/account/delete").expectProblem(401, "unauthorized");

        MockIdp.SERVER.verify();
    }

    @Test
    void aSessionWithoutAnIdTokenIs409AndTheIdpIsNotCalled() {
        var user = signedIn(UUID.randomUUID(), null);

        var res = api.withCookie(user).post("/account/delete").expect(409);

        assertThat(res.<String>json("$.error")).isEqualTo("id_token_missing");
        MockIdp.SERVER.verify();
    }

    @Test
    void getIsNotARedirectAnyMoreAndTheIdpIsNotCalled() {
        var user = signedIn(UUID.randomUUID(), TOKEN);

        var res = api.withCookie(user).get("/account/delete");

        assertThat(res.raw().getStatus()).isNotIn(301, 302, 303, 307, 308);
        assertThat(res.header("Location")).isNull();
        MockIdp.SERVER.verify();
    }

    @Test
    void otherMethodsAreStillRefused() {
        var user = Sessions.signedIn(sessions, UUID.randomUUID());

        for (var m : new HttpMethod[] {HttpMethod.PUT, HttpMethod.DELETE, HttpMethod.PATCH}) {
            assertThat(api.withCookie(user).send(m, "/account/delete", null).raw().getStatus()).as(m.name())
                    .isBetween(400, 499);
        }
    }
}
