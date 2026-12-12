package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.PortalPaths;
import com.javanix.portal.identity.UserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code POST /account/delete}: deletes the signed-in user's IdP account. It sits behind the CSRF check and the
 * authorization rules, so it is only reached by an authenticated request with a valid CSRF token (anonymous gets 401,
 * a missing token 403, as for any API path). It takes the {@link UserPrincipal#idToken() ID token} of the session and
 * has {@link IdpAccountClient} call the IdP server to server, then answers 200 {@code application/json} with the IdP's
 * {@code {"redirect": <url or null>}} and {@code Cache-Control: no-store}. If the IdP refuses or cannot be reached the
 * answer is 502 {@code {"error":"idp_unreachable"}} and nothing changes (the user can retry); a session without an ID
 * token (signed in before it was kept) gets 409 {@code {"error":"id_token_missing"}} and can use the GET page instead.
 * <p>
 * The app's own session is deliberately not ended here: the IdP's back-channel account-deleted notice ends the
 * sessions and calls {@code AccountErasure}, the single place that erases app data. The token, the secret and the
 * IdP's answer are never logged.
 */
public class AccountDeleteFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AccountDeleteFilter.class);

    private final IdpAccountClient idp;
    private final JsonMapper json;

    public AccountDeleteFilter(IdpAccountClient idp, JsonMapper json) {
        this.idp = idp;
        this.json = json;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !PortalPaths.ACCOUNT_DELETE.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            // not reachable behind the authorization rules; refuse rather than guess
            reply(response, HttpServletResponse.SC_UNAUTHORIZED, "{\"error\":\"unauthorized\"}");
            return;
        }
        if (principal.idToken() == null || principal.idToken().isBlank()) {
            reply(response, HttpServletResponse.SC_CONFLICT, "{\"error\":\"id_token_missing\"}");
            return;
        }
        try {
            var erased = idp.erase(principal.idToken());
            var body = new java.util.LinkedHashMap<String, Object>();
            body.put("redirect", erased.redirect());
            reply(response, HttpServletResponse.SC_OK, json.writeValueAsString(body));
        } catch (IdpAccountClient.IdpUnavailableException e) {
            log.warn("Account deletion at the IdP failed ({}); the session is kept", IdpAccountClient.describe(e));
            reply(response, HttpServletResponse.SC_BAD_GATEWAY, "{\"error\":\"idp_unreachable\"}");
        }
    }

    private static void reply(HttpServletResponse response, int status, String body) throws IOException {
        response.setStatus(status);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }
}
