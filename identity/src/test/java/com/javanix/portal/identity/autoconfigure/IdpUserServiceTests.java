package com.javanix.portal.identity.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.javanix.portal.identity.PortalAccounts;
import com.javanix.portal.identity.UserPrincipal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

class IdpUserServiceTests {

    private final PortalAccounts accounts = (profile, locale) -> UUID.fromString(profile.externalId());
    private final IdpUserService service = new IdpUserService(accounts, List.of("en"));

    @Test
    void sessionPrincipalCarriesTheLoginProfile() {
        var sub = UUID.randomUUID();

        var principal = (UserPrincipal) service.loadUser(request(sub.toString(), "octo", "Octo Cat"));

        assertThat(principal.id()).isEqualTo(sub);
        assertThat(principal.displayName()).isEqualTo("Octo Cat");
        assertThat(principal.avatarUrl()).isEqualTo("https://a/x.png");
    }

    @Test
    void displayNameFallsBackToTheLoginWhenTheNameIsBlank() {
        var principal = (UserPrincipal) service.loadUser(request(UUID.randomUUID().toString(), "octo", " "));

        assertThat(principal.displayName()).isEqualTo("octo");
    }

    @Test
    void aSubjectThatIsNotAUuidFailsTheLoginInsteadOfErroring() {
        assertThatThrownBy(() -> service.loadUser(request("not-a-uuid", "octo", "Octo")))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class,
                        e -> assertThat(e.getError().getErrorCode()).isEqualTo("invalid_id_token"));
    }

    private static OidcUserRequest request(String sub, String login, String name) {
        var registration = ClientRegistration.withRegistrationId("idp").clientId("c")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).redirectUri("http://localhost/cb")
                .authorizationUri("http://idp/authorize").tokenUri("http://idp/token").build();
        var now = Instant.now();
        var accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "access", now, now.plusSeconds(60));
        var idToken = OidcIdToken.withTokenValue("id").subject(sub).claim("preferred_username", login)
                .claim("name", name).claim("picture", "https://a/x.png").issuedAt(now).expiresAt(now.plusSeconds(60))
                .build();
        return new OidcUserRequest(registration, accessToken, idToken);
    }
}
