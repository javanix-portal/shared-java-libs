package com.javanix.portal.identity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Persistence boundary for the service-owned user lifecycle row. Each app maps this to its own schema. */
public interface PortalAccountStore {

    Optional<PortalAccountState> loadAccountState(UUID id);

    void createAccount(UUID id, Instant createdAt);

    void deleteAccount(UUID id);
}
