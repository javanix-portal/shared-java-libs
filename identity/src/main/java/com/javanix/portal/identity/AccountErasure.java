package com.javanix.portal.identity;

/**
 * Optional SPI: erase everything the app holds about one portal user. The IdP calls it, through the library's
 * back-channel logout endpoint, after the user deleted the account at the identity provider (the logout token then carries
 * the {@code urn:javanix-portal:event:account-deleted} event). Provide one bean to take part; without it the endpoint
 * still ends the sessions and answers 2xx, but the app's data stays.
 * <p>
 * The IdP retries every five minutes until it gets a 2xx, so the implementation must be idempotent.
 */
@FunctionalInterface
public interface AccountErasure {

    /**
     * Erases all data of the user in this app (the user row, the credential and every user-owned table).
     * <p>
     * Idempotent: an unknown {@code sub} (never signed in here, or already erased) is a no-op success. Throw to signal
     * failure: the library then answers 500 and the IdP delivers the notice again. The library calls this after the
     * user's sessions were ended, outside any transaction of its own, so the implementation owns its transaction.
     *
     * @param sub the IdP subject: the internal user id as it was stored as the credential's {@code external_id}
     */
    void erase(String sub);
}
