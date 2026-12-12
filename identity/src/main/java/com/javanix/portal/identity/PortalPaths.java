package com.javanix.portal.identity;

/** The fixed paths of the sign-in flow, the same in every portal app (and in the IdP client registration). */
public final class PortalPaths {

    /** Where the IdP returns to; the redirect URI of the client is {@code <app origin>} plus this path. */
    public static final String OIDC_CALLBACK = "/api/v1/auth/oidc/callback";
    /** Where the IdP posts the back-channel logout token (OIDC Back-Channel Logout 1.0); under the public OIDC paths. */
    public static final String OIDC_BACKCHANNEL_LOGOUT = "/api/v1/auth/oidc/backchannel-logout";
    /** Starts the sign-in; Spring Security's own path for the registration {@code idp}. */
    public static final String OIDC_START = "/oauth2/authorization/idp";
    /**
     * Account deletion, same origin. Only {@code POST} is served: signed-in users only, CSRF-checked; the app calls the
     * IdP server to server with the session's ID token and answers {@code 200 {"redirect": ...}} (502
     * {@code {"error":"idp_unreachable"}} if the IdP fails, 409 {@code {"error":"id_token_missing"}} if the session has
     * no ID token: sign out and in again, then retry); the app's own session is ended later by the IdP's back-channel
     * notice. Any other method, GET included, gets the normal rules of an unknown path.
     */
    public static final String ACCOUNT_DELETE = "/account/delete";
    public static final String LOGOUT = "/api/v1/auth/logout";
    /** The SPA's sign-in route (a custom login page also stops Spring from serving its own page there). */
    public static final String LOGIN_PAGE = "/login";

    private PortalPaths() {
    }
}
