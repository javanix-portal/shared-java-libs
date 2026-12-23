package com.javanix.portal.identity;

import java.util.UUID;

/** Synchronous sign-up event; listeners can create service-specific defaults in the account transaction. */
public record UserCreatedEvent(UUID userId, String locale) {
}
