package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.UserPrincipal;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.session.FindByIndexNameSessionRepository;

/** Restores the full session TTL (the pre-auth session had 10 minutes) and always lands on {@code /}. */
class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final SimpleUrlAuthenticationSuccessHandler redirect = new SimpleUrlAuthenticationSuccessHandler("/");
    private final Duration sessionTtl;

    LoginSuccessHandler(Duration sessionTtl) {
        this.sessionTtl = sessionTtl;
        redirect.setAlwaysUseDefaultTargetUrl(true);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        // the session id was already rotated by the filter's session strategy
        var session = request.getSession();
        session.setMaxInactiveInterval((int) sessionTtl.toSeconds());
        // index the session by the IdP subject: that is how a back-channel logout finds it (the security context's own
        // name is the app's account id, which the IdP does not know)
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            var subject = IdTokenSubject.of(principal.idToken());
            if (subject != null) {
                session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, subject);
            }
        }
        redirect.onAuthenticationSuccess(request, response, authentication);
    }
}
