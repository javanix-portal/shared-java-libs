package com.javanix.portal.identity;

import java.util.UUID;

/**
 * Authenticated caller resolved from the portal OIDC session and the service-owned lifecycle row. A blank display name
 * (a session created before the principal carried one) falls back to {@code "user"}.
 */
public record CurrentUser(UUID id, String displayName, String avatarUrl) {

    public CurrentUser {
        if (displayName == null || displayName.isBlank()) {
            displayName = "user";
        }
    }

    public CurrentUser(UUID id) {
        this(id, null, null);
    }
}
