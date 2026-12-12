package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.AccountErasure;
import com.javanix.portal.identity.PortalPaths;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * OIDC Back-Channel Logout 1.0, the receiving side: the IdP posts a signed {@code logout_token} here when the user signs
 * out anywhere, and every session of that IdP subject ends. It is a filter in front of the CSRF check on purpose: the
 * caller is the IdP, not a browser, and the request authenticates itself by the token's signature.
 * <p>
 * The token must verify against the IdP's keys, come from the configured issuer, name this client in {@code aud}, carry
 * the back-channel logout event, a {@code sub} and a {@code jti}, and must not carry a {@code nonce} (that would be an ID
 * token). Sessions are found by the principal-name index, which the sign-in fills with the IdP subject. Ending sessions is
 * idempotent: a subject without sessions is a success.
 * <p>
 * A token that also carries {@link #ACCOUNT_DELETED_EVENT} means the user deleted the account at the IdP: after the
 * sessions are ended the optional {@link AccountErasure} runs, and the answer is 200 only when it returned. If it throws
 * the answer is 500 and the IdP retries; without an {@code AccountErasure} the event is acknowledged and nothing is erased.
 */
public class BackchannelLogoutFilter extends OncePerRequestFilter {

    static final String EVENT = "http://schemas.openid.net/event/backchannel-logout";
    /** Sent by the portal IdP in addition to {@link #EVENT} when the user deleted the account. */
    static final String ACCOUNT_DELETED_EVENT = "urn:javanix-portal:event:account-deleted";
    private static final Logger log = LoggerFactory.getLogger(BackchannelLogoutFilter.class);

    /** The type header the spec recommends for a logout token; Spring's decoder accepts only {@code JWT} unless told. */
    public static void acceptLogoutTokenType(ConfigurableJWTProcessor<SecurityContext> processor) {
        processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(new JOSEObjectType("logout+jwt"), JOSEObjectType.JWT, null));
    }

    /** Signature-independent checks: not expired, the issuer, and a {@code typ} of {@code logout+jwt} (or plain {@code JWT}). */
    public static OAuth2TokenValidator<Jwt> validator(String issuer) {
        return new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(), new JwtIssuerValidator(issuer),
                new JwtTypeValidator("logout+jwt", "JWT"));
    }

    private final JwtDecoder decoder;
    private final String clientId;
    private final FindByIndexNameSessionRepository<?> sessions;
    private final AccountErasure erasure;

    public BackchannelLogoutFilter(JwtDecoder decoder, String clientId, FindByIndexNameSessionRepository<?> sessions) {
        this(decoder, clientId, sessions, null);
    }

    /** @param erasure runs on the account-deleted event; null acknowledges the event without erasing */
    public BackchannelLogoutFilter(JwtDecoder decoder, String clientId, FindByIndexNameSessionRepository<?> sessions,
            AccountErasure erasure) {
        this.decoder = decoder;
        this.clientId = clientId;
        this.sessions = sessions;
        this.erasure = erasure;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !PortalPaths.OIDC_BACKCHANNEL_LOGOUT.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        var verified = verified(request.getParameter("logout_token"));
        if (verified == null) {
            reply(response, HttpServletResponse.SC_BAD_REQUEST, "invalid_request");
            return;
        }
        var ids = sessions.findByPrincipalName(verified.subject()).keySet();
        ids.forEach(sessions::deleteById);
        log.info("Back-channel logout: {} session(s) ended", ids.size());
        if (verified.accountDeleted() && erasure != null) {
            try {
                erasure.erase(verified.subject());
            } catch (RuntimeException e) {
                // the class only: a message could carry the subject or user data; the IdP retries on 5xx
                log.error("Account erasure failed ({}); the IdP will retry", e.getClass().getSimpleName());
                reply(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "erasure_failed");
                return;
            }
            log.info("Account erasure done");
        } else if (verified.accountDeleted()) {
            log.info("Account-deleted event acknowledged without erasure (no AccountErasure bean)");
        }
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /** A valid logout token: its subject and whether it also carries the account-deleted event. */
    record Verified(String subject, boolean accountDeleted) {
    }

    /** The {@code sub} of a valid logout token, else null. Reasons are not reported to the caller. */
    String verifiedSubject(String token) {
        var verified = verified(token);
        return verified == null ? null : verified.subject();
    }

    Verified verified(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Jwt jwt = decoder.decode(token);
            var problem = problem(jwt);
            if (problem != null) {
                log.warn("Back-channel logout rejected: {}", problem);
                return null;
            }
            return new Verified(jwt.getSubject(), jwt.getClaim("events") instanceof Map<?, ?> events
                    && events.containsKey(ACCOUNT_DELETED_EVENT));
        } catch (JwtException e) {
            // the validators' own descriptions name the failed rule ("The iss claim is not valid"), never a value
            log.warn("Back-channel logout rejected: {}", e instanceof JwtValidationException v
                    ? v.getErrors().stream().map(OAuth2Error::getDescription).toList() : e.getClass().getSimpleName());
            return null;
        }
    }

    /** What is wrong with a token whose signature and issuer are fine, else null; names the rule, never a value. */
    private String problem(Jwt jwt) {
        var audience = jwt.getAudience();
        if (audience == null || !audience.contains(clientId)) {
            return "audience";
        }
        if (!(jwt.getClaim("events") instanceof Map<?, ?> events) || !events.containsKey(EVENT)) {
            return "events";
        }
        if (jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            return "sub";
        }
        if (jwt.getId() == null) {
            return "jti";
        }
        return jwt.hasClaim("nonce") ? "nonce" : null;
    }

    private static void reply(HttpServletResponse response, int status, String error) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"" + error + "\"}");
    }
}
