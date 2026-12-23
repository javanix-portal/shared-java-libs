package com.javanix.portal.identity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/** Resolves the authenticated caller and rejects missing, deleted, or disabled service accounts. */
public class CurrentUserProvider {

    private static final String REQUEST_ATTRIBUTE = CurrentUserProvider.class.getName() + ".current";

    private static final int MAX_CACHED_ACCOUNTS = 10_000;

    private final PortalAccountStore accounts;
    private final Duration cacheTtl;
    private final Clock clock;
    private final Map<UUID, Instant> activeUntil = new ConcurrentHashMap<>();

    /** Checks the store once per request. */
    public CurrentUserProvider(PortalAccountStore accounts) {
        this(accounts, Duration.ZERO, Clock.systemUTC());
    }

    /**
     * @param cacheTtl how long an account found active is trusted across requests; zero disables the cache. A disabled
     *                 or deleted account is rejected after at most this long.
     */
    public CurrentUserProvider(PortalAccountStore accounts, Duration cacheTtl, Clock clock) {
        this.accounts = accounts;
        this.cacheTtl = cacheTtl;
        this.clock = clock;
    }

    /** @throws NotAuthenticatedException when the request has no active local account */
    public CurrentUser current() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new NotAuthenticatedException();
        }

        var request = RequestContextHolder.getRequestAttributes();
        if (request != null && request.getAttribute(REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST)
                instanceof CurrentUser known && known.id().equals(principal.id())) {
            return known;
        }

        if (!isActive(principal.id())) {
            throw new NotAuthenticatedException();
        }

        var current = new CurrentUser(principal.id(), principal.displayName(), principal.avatarUrl());
        if (request != null) {
            request.setAttribute(REQUEST_ATTRIBUTE, current, RequestAttributes.SCOPE_REQUEST);
        }
        return current;
    }

    private boolean isActive(UUID id) {
        var now = clock.instant();
        if (!cacheTtl.isZero() && activeUntil.getOrDefault(id, Instant.MIN).isAfter(now)) {
            return true;
        }
        var active = accounts.loadAccountState(id).map(state -> !state.disabled()).orElse(false);
        if (!cacheTtl.isZero()) {
            if (!active) {
                activeUntil.remove(id);
            } else {
                if (activeUntil.size() >= MAX_CACHED_ACCOUNTS) {
                    activeUntil.clear();
                }
                activeUntil.put(id, now.plus(cacheTtl));
            }
        }
        return active;
    }
}
