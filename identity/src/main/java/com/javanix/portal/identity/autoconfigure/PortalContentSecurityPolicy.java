package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.ContentSecurityPolicy;
import com.javanix.portal.identity.PortalProperties;
import com.javanix.portal.identity.PortalSecurityCustomizer;
import java.util.List;

/**
 * The base policy of every portal app, then the properties, then the customizers. Everything the SPA loads comes from
 * the app's own origin (one bundle, the API behind the same host). Styles may be inline because the SPAs set style
 * attributes; scripts may not. The only other origins are the avatar host and the host of {@code apps.json}: the
 * switcher fetches the file (connect-src) and shows the icons it lists (img-src). Every app serves its own icon at
 * {@code /icon.svg} on its own host, a sibling of the {@code apps.json} host ({@code apps.example.com},
 * {@code rwx.example.com}), so img-src also gets {@code https://*.example.com}. Anything else an app needs
 * (a map's worker and blob images, cover hosts, a manifest) is added by that app.
 */
final class PortalContentSecurityPolicy {

    private PortalContentSecurityPolicy() {
    }

    static ContentSecurityPolicy of(PortalProperties portal, List<PortalSecurityCustomizer> customizers) {
        var apps = portal.appsUrl();
        var portalOrigin = apps == null ? "" : apps.getScheme() + "://" + apps.getAuthority();
        var siblings = siblingOrigins(apps);
        var csp = new ContentSecurityPolicy()
                .set("default-src", "'self'")
                .set("script-src", "'self'")
                .set("style-src", "'self'", "'unsafe-inline'")
                .set("img-src", "'self'", "data:")
                .add("img-src", portal.security().avatarHost(), portalOrigin, siblings)
                .set("font-src", "'self'", "data:")
                .set("connect-src", "'self'")
                .add("connect-src", portalOrigin)
                .set("object-src", "'none'")
                .set("base-uri", "'self'")
                .set("form-action", "'self'")
                .set("frame-ancestors", "'none'");
        portal.security().csp().forEach((directive, sources) -> csp.add(directive, sources.toArray(String[]::new)));
        customizers.forEach(c -> c.contentSecurityPolicy(csp));
        return csp;
    }

    /**
     * {@code scheme://*.parent[:port]} for an {@code apps.json} host like {@code apps.example.com}, so that the icons of
     * the sibling apps load. Empty for no URL, an IP address or a host whose parent is a public suffix candidate
     * ({@code apps.com}): a wildcard there would be too wide. {@code *.localhost} is allowed for local runs.
     */
    static String siblingOrigins(java.net.URI apps) {
        if (apps == null) {
            return "";
        }
        var host = apps.getHost();
        var dot = host.indexOf('.');
        if (dot < 1 || host.matches("[0-9.]+") || host.contains(":")) {
            return "";
        }
        var parent = host.substring(dot + 1);
        if (!parent.contains(".") && !parent.equals("localhost")) {
            return "";
        }
        var port = apps.getPort() < 0 ? "" : ":" + apps.getPort();
        return apps.getScheme() + "://*." + parent + port;
    }
}
