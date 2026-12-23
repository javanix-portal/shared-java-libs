package com.javanix.portal.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.MapSession;

/** The common account lifecycle on an in-memory store: what every portal app gets from the library. */
class PortalAccountManagerTests {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final FakeStore store = new FakeStore();
    private final FakeSessions sessions = new FakeSessions();
    private final List<Object> events = new ArrayList<>();
    private final PortalAccountManager manager = new PortalAccountManager(store, sessions, events::add,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void firstLoginUsesTheSubjectAsIdAndPublishesTheEventOnce() {
        var sub = UUID.randomUUID();

        assertThat(manager.loginOrCreate(profile(sub), "uk")).isEqualTo(sub);
        assertThat(manager.loginOrCreate(profile(sub), "ru")).isEqualTo(sub);

        assertThat(store.created).containsEntry(sub, NOW).hasSize(1);
        assertThat(events).containsExactly(new UserCreatedEvent(sub, "uk"));
    }

    @Test
    void disabledAccountCannotLogIn() {
        var sub = UUID.randomUUID();
        store.states.put(sub, new PortalAccountState(true));

        assertThatThrownBy(() -> manager.loginOrCreate(profile(sub), "en")).isInstanceOf(AccountDisabledException.class);
        assertThat(events).isEmpty();
    }

    @Test
    void eraseRemovesTheRowAndEverySessionOfThatUserOnlyAndIsIdempotent() {
        var sub = UUID.randomUUID();
        var other = UUID.randomUUID();
        store.states.put(sub, new PortalAccountState(false));
        store.states.put(other, new PortalAccountState(false));
        sessions.add("s1", sub);
        sessions.add("s2", sub);
        sessions.add("s3", other);

        manager.erase(sub.toString());
        manager.erase(sub.toString());
        manager.erase("never-signed-in-here");

        assertThat(store.states).containsOnlyKeys(other);
        assertThat(sessions.ids()).containsExactly("s3");
    }

    private static ExternalProfile profile(UUID sub) {
        return new ExternalProfile(sub.toString(), "login", "Name", null);
    }

    static class FakeStore implements PortalAccountStore {
        final Map<UUID, PortalAccountState> states = new HashMap<>();
        final Map<UUID, Instant> created = new HashMap<>();

        @Override
        public Optional<PortalAccountState> loadAccountState(UUID id) {
            return Optional.ofNullable(states.get(id));
        }

        @Override
        public void createAccount(UUID id, Instant createdAt) {
            states.put(id, new PortalAccountState(false));
            created.put(id, createdAt);
        }

        @Override
        public void deleteAccount(UUID id) {
            states.remove(id);
        }
    }

    static class FakeSessions implements FindByIndexNameSessionRepository<MapSession> {
        private final Map<String, MapSession> sessions = new HashMap<>();

        void add(String id, UUID principal) {
            var session = new MapSession(id);
            session.setAttribute(PRINCIPAL_NAME_INDEX_NAME, principal.toString());
            sessions.put(id, session);
        }

        List<String> ids() {
            return List.copyOf(sessions.keySet());
        }

        @Override
        public Map<String, MapSession> findByIndexNameAndIndexValue(String indexName, String indexValue) {
            var found = new HashMap<String, MapSession>();
            sessions.forEach((id, s) -> {
                if (indexValue.equals(s.getAttribute(indexName))) {
                    found.put(id, s);
                }
            });
            return found;
        }

        @Override
        public MapSession createSession() {
            return new MapSession();
        }

        @Override
        public void save(MapSession session) {
            sessions.put(session.getId(), session);
        }

        @Override
        public MapSession findById(String id) {
            return sessions.get(id);
        }

        @Override
        public void deleteById(String id) {
            sessions.remove(id);
        }
    }
}
