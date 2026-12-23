package com.javanix.portal.identity;

import java.time.Clock;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.transaction.annotation.Transactional;

/** Common sign-in, lifecycle, session invalidation, and IdP erasure behavior for portal applications. */
public class PortalAccountManager implements PortalAccounts, AccountErasure {

    private final PortalAccountStore accounts;
    private final FindByIndexNameSessionRepository<?> sessions;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PortalAccountManager(PortalAccountStore accounts, FindByIndexNameSessionRepository<?> sessions,
            ApplicationEventPublisher events, Clock clock) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Retryable(includes = DataIntegrityViolationException.class, maxRetries = 3, delay = 20, jitter = 20)
    @Transactional
    public UUID loginOrCreate(ExternalProfile profile, String locale) {
        var userId = UUID.fromString(profile.externalId());
        var existing = accounts.loadAccountState(userId);
        if (existing.isPresent()) {
            if (existing.get().disabled()) {
                throw new AccountDisabledException();
            }
            return userId;
        }
        accounts.createAccount(userId, clock.instant());
        events.publishEvent(new UserCreatedEvent(userId, locale));
        return userId;
    }

    @Transactional
    public void delete(UUID userId) {
        sessions.findByPrincipalName(userId.toString()).keySet().forEach(sessions::deleteById);
        accounts.deleteAccount(userId);
    }

    @Override
    @Transactional
    public void erase(String sub) {
        UUID userId;
        try {
            userId = UUID.fromString(sub);
        } catch (IllegalArgumentException invalidSubject) {
            return;
        }
        if (accounts.loadAccountState(userId).isPresent()) {
            delete(userId);
        }
    }
}
