package com.javanix.portal.identity.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class IdpAccountClientTests {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    private IdpAccountClient client(String base) {
        return new IdpAccountClient(builder.build(), base, "my-app", "s3cr3t");
    }

    @Test
    void postsBasicCredentialsAndTheTokenAsFormAndReturnsTheRedirect() throws Exception {
        var basic = "Basic " + Base64.getEncoder().encodeToString("my-app:s3cr3t".getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo("https://idp.example.com/account/erase"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", basic))
                .andExpect(header("Content-Type", "application/x-www-form-urlencoded"))
                .andExpect(content().string("id_token_hint=a.b-c_d%2B%2F%3D"))
                .andRespond(withSuccess("{\"redirect\":\"https://apps.example.com/bye\"}", MediaType.APPLICATION_JSON));

        assertThat(client("https://idp.example.com/").erase("a.b-c_d+/=").redirect())
                .isEqualTo("https://apps.example.com/bye");
        server.verify();
    }

    @Test
    void aNullRedirectIsPassedOn() throws Exception {
        server.expect(requestTo("https://idp.example.com/account/erase"))
                .andRespond(withSuccess("{\"redirect\":null}", MediaType.APPLICATION_JSON));

        assertThat(client("https://idp.example.com").erase("tok").redirect()).isNull();
    }

    @Test
    void clientCredentialsAreFormEncodedBeforeBase64() throws Exception {
        var basic = "Basic " + Base64.getEncoder().encodeToString("a%3Ab:p%40ss+w%25d".getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo("https://idp.example.com/account/erase")).andExpect(header("Authorization", basic))
                .andRespond(withSuccess("{\"redirect\":null}", MediaType.APPLICATION_JSON));

        new IdpAccountClient(builder.build(), "https://idp.example.com", "a:b", "p@ss w%d").erase("tok");
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 500, 503})
    void anErrorStatusIsUnavailable(int status) {
        server.expect(requestTo("https://idp.example.com/account/erase"))
                .andRespond(withStatus(HttpStatus.valueOf(status)).body("{\"secret\":\"detail\"}"));

        assertThatThrownBy(() -> client("https://idp.example.com").erase("tok"))
                .isInstanceOf(IdpAccountClient.IdpUnavailableException.class)
                .hasMessage(null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not json", "[]", "{}", "{\"redirect\":1}", "{\"redirect\":{}}"})
    void anUnusableAnswerIsUnavailable(String body) {
        server.expect(requestTo("https://idp.example.com/account/erase"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client("https://idp.example.com").erase("tok"))
                .isInstanceOf(IdpAccountClient.IdpUnavailableException.class);
    }

    @Test
    void aSlowIdpTimesOutAndNothingListensIsUnavailable() throws Exception {
        var http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/account/erase", exchange -> {
            try {
                Thread.sleep(2_000);
                exchange.sendResponseHeaders(200, -1);
            } catch (Exception ignored) {
                // the client gave up
            } finally {
                exchange.close();
            }
        });
        http.start();
        var base = "http://127.0.0.1:" + http.getAddress().getPort();
        try {
            var client = IdpAccountClient.create(RestClient.builder(), base, "id", "secret", Duration.ofMillis(300),
                    Duration.ofMillis(300));
            var started = System.nanoTime();
            assertThatThrownBy(() -> client.erase("tok")).isInstanceOf(IdpAccountClient.IdpUnavailableException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(1500).dividedBy(1000));
        } finally {
            http.stop(0);
        }
        var refused = IdpAccountClient.create(RestClient.builder(), base, "id", "secret", Duration.ofMillis(300),
                Duration.ofMillis(300));
        assertThatThrownBy(() -> refused.erase("tok")).isInstanceOf(IdpAccountClient.IdpUnavailableException.class);
    }
}
