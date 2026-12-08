package com.javanix.portal.identity.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;

class PortalContentSecurityPolicyTests {

    @Test
    void siblingHostsOfTheAppsJsonHostAreAllowedForIcons() {
        assertThat(PortalContentSecurityPolicy.siblingOrigins(URI.create("https://apps.example.com/apps.json")))
                .isEqualTo("https://*.example.com");
        assertThat(PortalContentSecurityPolicy.siblingOrigins(URI.create("http://apps.localhost:9000/apps.json")))
                .isEqualTo("http://*.localhost:9000");
    }

    @Test
    void noWildcardWhenItWouldBeTooWideOrMeaningless() {
        assertThat(PortalContentSecurityPolicy.siblingOrigins(null)).isEmpty();
        assertThat(PortalContentSecurityPolicy.siblingOrigins(URI.create("https://apps.com/apps.json"))).isEmpty();
        assertThat(PortalContentSecurityPolicy.siblingOrigins(URI.create("http://localhost:9000/apps.json"))).isEmpty();
        assertThat(PortalContentSecurityPolicy.siblingOrigins(URI.create("http://10.0.0.5:9000/apps.json"))).isEmpty();
    }
}
