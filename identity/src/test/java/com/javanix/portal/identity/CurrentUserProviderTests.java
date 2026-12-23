package com.javanix.portal.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class CurrentUserProviderTests {

    private final UUID id = UUID.randomUUID();
    private PortalAccountState state = new PortalAccountState(false);
    private int lookups;

    private final CurrentUserProvider provider = new CurrentUserProvider(new PortalAccountStore() {
        @Override
        public Optional<PortalAccountState> loadAccountState(UUID userId) {
            lookups++;
            return userId.equals(id) ? Optional.ofNullable(state) : Optional.empty();
        }

        @Override
        public void createAccount(UUID userId, Instant createdAt) {
        }

        @Override
        public void deleteAccount(UUID userId) {
        }
    });

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resolvesThePrincipalWithItsDisplayClaims() {
        signIn(new UserPrincipal(id, "token", "Octo Cat", "https://a/x.png"));

        assertThat(provider.current()).isEqualTo(new CurrentUser(id, "Octo Cat", "https://a/x.png"));
    }

    @Test
    void sessionWithoutDisplayNameFallsBackToUser() {
        signIn(new UserPrincipal(id, "token"));

        assertThat(provider.current().displayName()).isEqualTo("user");
    }

    @Test
    void noAuthenticationDeletedAndDisabledAccountsAreNotAuthenticated() {
        assertThatThrownBy(provider::current).isInstanceOf(NotAuthenticatedException.class);

        signIn(new UserPrincipal(id, "token"));
        state = new PortalAccountState(true);
        assertThatThrownBy(provider::current).isInstanceOf(NotAuthenticatedException.class);

        state = null;
        assertThatThrownBy(provider::current).isInstanceOf(NotAuthenticatedException.class);
    }

    @Test
    void aForeignPrincipalTypeIsNotAuthenticated() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("someone", "x", "ROLE_USER"));

        assertThatThrownBy(provider::current).isInstanceOf(NotAuthenticatedException.class);
        assertThat(lookups).isZero();
    }

    @Test
    void anActiveAccountIsTrustedForTheCacheTtlAndCheckedAgainAfterIt() {
        var clock = new MutableClock(Instant.parse("2026-12-01T10:00:00Z"));
        var cached = new CurrentUserProvider(store(), Duration.ofSeconds(5), clock);
        signIn(new UserPrincipal(id, "token"));

        cached.current();
        cached.current();
        assertThat(lookups).isEqualTo(1);

        state = new PortalAccountState(true);
        clock.advance(Duration.ofSeconds(4));
        cached.current();
        assertThat(lookups).isEqualTo(1);

        clock.advance(Duration.ofSeconds(2));
        assertThatThrownBy(cached::current).isInstanceOf(NotAuthenticatedException.class);
        assertThat(lookups).isEqualTo(2);
    }

    @Test
    void withoutATtlEveryRequestAsksTheStore() {
        signIn(new UserPrincipal(id, "token"));

        provider.current();
        provider.current();

        assertThat(lookups).isEqualTo(2);
    }

    private PortalAccountStore store() {
        return new PortalAccountStore() {
            @Override
            public Optional<PortalAccountState> loadAccountState(UUID userId) {
                lookups++;
                return userId.equals(id) ? Optional.ofNullable(state) : Optional.empty();
            }

            @Override
            public void createAccount(UUID userId, Instant createdAt) {
            }

            @Override
            public void deleteAccount(UUID userId) {
            }
        };
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private void signIn(UserPrincipal principal) {
        var authentication = new TestingAuthenticationToken(principal, "n/a", "ROLE_USER");
        authentication.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
