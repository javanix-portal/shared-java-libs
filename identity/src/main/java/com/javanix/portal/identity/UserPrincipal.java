package com.javanix.portal.identity;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * Principal stored in the server-side session. It carries the account id, the current display name and avatar from the
 * validated login response, and the raw ID token string needed by the IdP's end-session endpoint as {@code id_token_hint}.
 * Profile claims are session-scoped and are not written to the portal account tables. It is an {@code OidcUser} only so
 * the oauth2Login filter accepts it for an OpenID registration; {@link #getClaims()} remains empty. The token is null
 * for sessions that did not come from IdP login. {@link #getIdToken()} wraps it in a claim-less token because Spring's
 * logout handler reads the value from an {@code OidcIdToken}.
 */
public record UserPrincipal(UUID id, String idToken, String displayName, String avatarUrl) implements OidcUser, Serializable {

    /** Creates a principal without display claims. */
    public UserPrincipal(UUID id, String idToken) {
        this(id, idToken, null, null);
    }

    @Override
    public Map<String, Object> getClaims() {
        return Map.of();
    }

    @Override
    public Map<String, Object> getAttributes() {
        return Map.of();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return null;
    }

    @Override
    public OidcIdToken getIdToken() {
        return idToken == null ? null : new OidcIdToken(idToken, null, null, Map.of("sub", id.toString()));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getName() {
        return id.toString();
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
