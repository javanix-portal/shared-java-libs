package com.javanix.portal.identity.autoconfigure;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The server-to-server call that deletes the user's IdP account: {@code POST <base>/account/erase} with HTTP Basic
 * (client id and secret, each form-encoded first as RFC 6749 section 2.3.1 says, like Spring's token request) and the
 * form body {@code id_token_hint=<ID token>}. The IdP answers 200 {@code {"redirect": <url or null>}}. Replaceable: the
 * auto-configuration backs off when the app defines its own bean (the tests do, with a {@code MockRestServiceServer}).
 * Never logs the token, the secret or the IdP's answer.
 */
public class IdpAccountClient {

    /** The IdP's path, relative to its base URL. */
    static final String ERASE_PATH = "/account/erase";

    /** The IdP accepted the request; {@code redirect} is where to send the browser afterwards, or null. */
    public record Erased(String redirect) {
    }

    /** The IdP could not be reached, refused, or answered something unusable. Carries no message on purpose. */
    public static class IdpUnavailableException extends Exception {

        IdpUnavailableException(Throwable cause) {
            super(null, cause, false, false);
        }
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient client;
    private final String url;
    private final String basicUser;
    private final String basicPassword;

    /** @param client its base URL is not used; requests go to {@code baseUrl + /account/erase} */
    public IdpAccountClient(RestClient client, String baseUrl, String clientId, String clientSecret) {
        this.client = client;
        var base = baseUrl;
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        this.url = base + ERASE_PATH;
        this.basicUser = URLEncoder.encode(clientId, StandardCharsets.UTF_8);
        this.basicPassword = URLEncoder.encode(clientSecret, StandardCharsets.UTF_8);
    }

    /** A client with these connect and read timeouts. */
    public static IdpAccountClient create(RestClient.Builder builder, String baseUrl, String clientId,
            String clientSecret, Duration connectTimeout, Duration readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return new IdpAccountClient(builder.requestFactory(factory).build(), baseUrl, clientId, clientSecret);
    }

    public Erased erase(String idToken) throws IdpUnavailableException {
        try {
            var body = client.post().uri(url)
                    .headers(h -> h.setBasicAuth(basicUser, basicPassword))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body("id_token_hint=" + URLEncoder.encode(idToken, StandardCharsets.UTF_8))
                    .retrieve()
                    .body(String.class);
            return parse(body);
        } catch (RestClientException | IllegalArgumentException e) {
            throw new IdpUnavailableException(e);
        }
    }

    private static Erased parse(String body) throws IdpUnavailableException {
        try {
            JsonNode node = JSON.readTree(body == null ? "" : body);
            var redirect = node.get("redirect");
            if (!node.isObject() || redirect == null) {
                throw new IdpUnavailableException(null);
            }
            if (redirect.isNull()) {
                return new Erased(null);
            }
            if (!redirect.isString()) {
                throw new IdpUnavailableException(null);
            }
            return new Erased(redirect.asString());
        } catch (tools.jackson.core.JacksonException e) {
            throw new IdpUnavailableException(e);
        }
    }

    /** For diagnostics that must not leak anything: the exception class, plus the HTTP status when there is one. */
    static String describe(Throwable e) {
        var cause = e.getCause() == null ? e : e.getCause();
        return cause instanceof org.springframework.web.client.RestClientResponseException r
                ? cause.getClass().getSimpleName() + " " + r.getStatusCode().value()
                : cause.getClass().getSimpleName();
    }
}
