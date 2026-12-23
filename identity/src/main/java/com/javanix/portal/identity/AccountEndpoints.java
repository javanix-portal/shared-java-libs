package com.javanix.portal.identity;

import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.function.BiFunction;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/**
 * The parts of {@code DELETE /me} and {@code GET /me/export} that are the same in every portal app. The app's
 * controller keeps its generated API contract and the app-specific export content.
 */
public class AccountEndpoints {

    private final CurrentUserProvider currentUser;
    private final PortalAccountManager accounts;
    private final Clock clock;

    public AccountEndpoints(CurrentUserProvider currentUser, PortalAccountManager accounts, Clock clock) {
        this.currentUser = currentUser;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** Deletes the caller's data in this app and every session of theirs, then ends the current session. */
    public void deleteMe(HttpSession session) {
        accounts.delete(currentUser.current().id());
        session.invalidate();
    }

    /**
     * A JSON attachment named {@code <filePrefix>-export-<UTC date>.json} with the body the app assembles for the caller.
     */
    public <T> ResponseEntity<T> export(String filePrefix, BiFunction<CurrentUser, OffsetDateTime, T> assemble) {
        var user = currentUser.current();
        var exportedAt = OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
        var disposition = ContentDisposition.attachment()
                .filename(filePrefix + "-export-" + exportedAt.toLocalDate() + ".json").build();
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(assemble.apply(user, exportedAt));
    }
}
