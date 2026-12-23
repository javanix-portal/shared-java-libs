package com.javanix.portal.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AccountEndpointsTests {

    private final UUID id = UUID.randomUUID();
    private final PortalAccountManagerTests.FakeStore store = new PortalAccountManagerTests.FakeStore();
    private final PortalAccountManagerTests.FakeSessions sessions = new PortalAccountManagerTests.FakeSessions();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T23:30:00Z"), ZoneOffset.UTC);
    private final AccountEndpoints endpoints = new AccountEndpoints(new CurrentUserProvider(store),
            new PortalAccountManager(store, sessions, event -> { }, clock), clock);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deleteRemovesTheAccountAllItsSessionsAndEndsTheCurrentOne() {
        signIn();
        sessions.add("other-device", id);
        var current = new MockHttpSession();

        endpoints.deleteMe(current);

        assertThat(store.loadAccountState(id)).isEmpty();
        assertThat(sessions.ids()).isEmpty();
        assertThat(current.isInvalid()).isTrue();
    }

    @Test
    void exportIsANamedUtcDatedJsonAttachmentOfTheCallersData() {
        signIn();

        var response = endpoints.export("blog", (user, at) -> user.displayName() + "@" + at.toLocalDate());

        assertThat(response.getBody()).isEqualTo("Octo@2026-12-01");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("attachment").contains("blog-export-2026-12-01.json");
    }

    private void signIn() {
        store.states.put(id, new PortalAccountState(false));
        var authentication = new TestingAuthenticationToken(new UserPrincipal(id, "t", "Octo", null), "n/a", "ROLE_USER");
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
