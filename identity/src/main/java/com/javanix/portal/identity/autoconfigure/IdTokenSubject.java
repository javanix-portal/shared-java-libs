package com.javanix.portal.identity.autoconfigure;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/** The {@code sub} of an ID token that Spring has already validated; no signature check here, it is only read back. */
final class IdTokenSubject {

    private static final Pattern SUB = Pattern.compile("\"sub\"\\s*:\\s*\"([^\"]+)\"");

    private IdTokenSubject() {
    }

    static String of(String idToken) {
        if (idToken == null) {
            return null;
        }
        var parts = idToken.split("\\.");
        if (parts.length < 2) {
            return null;
        }
        try {
            var payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            var m = SUB.matcher(payload);
            return m.find() ? m.group(1) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
