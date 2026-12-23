package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.AccountDisabledException;
import com.javanix.portal.identity.ExternalProfile;
import com.javanix.portal.identity.PortalAccounts;
import com.javanix.portal.identity.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/**
 * Turns the validated ID token into an account through {@link PortalAccounts} and creates the session principal with
 * its id, display name, avatar and raw ID token. Profile claims come from the ID token; no userinfo request is made.
 */
class IdpUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private final PortalAccounts accounts;
    private final AcceptHeaderLocaleResolver locales = new AcceptHeaderLocaleResolver();
    private final String defaultLocale;

    IdpUserService(PortalAccounts accounts, List<String> signUpLocales) {
        this.accounts = accounts;
        this.defaultLocale = signUpLocales.getFirst();
        locales.setSupportedLocales(signUpLocales.stream().map(Locale::of).toList());
        // without it a request without the header gets the server's default locale
        locales.setDefaultLocale(Locale.of(defaultLocale));
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        var token = request.getIdToken();
        // sub is already required by Spring's ID token validation; the login is ours to require
        if (token.getSubject() == null || token.getPreferredUsername() == null || token.getPreferredUsername().isBlank()) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_id_token"));
        }
        var profile = new ExternalProfile(token.getSubject(), token.getPreferredUsername(), token.getFullName(),
                token.getPicture());
        try {
            var displayName = profile.name() == null || profile.name().isBlank() ? profile.login() : profile.name();
            return new UserPrincipal(accounts.loginOrCreate(profile, signUpLocale()), token.getTokenValue(),
                    displayName, profile.avatarUrl());
        } catch (IllegalArgumentException e) {
            // the shared account lifecycle keys accounts by the IdP's UUID subject
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_id_token"), e);
        } catch (AccountDisabledException e) {
            // surfaces as the generic login failure; no session is created
            throw new OAuth2AuthenticationException(new OAuth2Error("account_disabled"), e);
        }
    }

    /** The OIDC callback is the browser's own redirect, so its Accept-Language is the user's device language. */
    private String signUpLocale() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? signUpLocale(attributes.getRequest()) : defaultLocale;
    }

    /** The supported locale best matching the header; the default when nothing supported matches. */
    String signUpLocale(HttpServletRequest request) {
        return locales.resolveLocale(request).getLanguage();
    }
}
