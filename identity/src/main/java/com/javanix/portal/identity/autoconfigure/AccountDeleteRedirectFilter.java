package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.PortalPaths;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * {@code GET /account/delete}: 302 to the IdP's account deletion page. The target is built only from the configured
 * issuer (no request value, so no open redirect). It works without a session on purpose: the app erased the user's data
 * and ended the session before sending the user here. A filter in front of the CSRF and authorization checks; a GET is
 * never CSRF-checked, and every other method falls through to the normal rules (and is refused there).
 */
public class AccountDeleteRedirectFilter extends OncePerRequestFilter {

    private final String target;

    /** @param issuer the public issuer; a trailing slash is dropped */
    public AccountDeleteRedirectFilter(String issuer) {
        var base = issuer;
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        this.target = base + PortalPaths.ACCOUNT_DELETE;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod()) || !PortalPaths.ACCOUNT_DELETE.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader(HttpHeaders.LOCATION, target);
    }
}
