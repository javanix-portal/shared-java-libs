package com.javanix.portal.identity;

import java.util.UUID;

/** Sign-in SPI used by the shared OIDC user service. {@link PortalAccountManager} provides the common implementation. */
public interface PortalAccounts {

    /**
     * Logs the user in or creates it.
     *
     * @param signUpLocale one of {@code portal.security.sign-up-locales}, from the callback's Accept-Language
     * @return the user id that becomes {@link UserPrincipal#id()}
     * @throws AccountDisabledException when the account is disabled: the login fails and no session is created
     */
    UUID loginOrCreate(ExternalProfile profile, String signUpLocale);
}
