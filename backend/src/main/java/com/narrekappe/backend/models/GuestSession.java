package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.time.Instant;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record GuestSession(UUID id, UUID studentId, Mode mode, Instant createdAt) {
    public enum Mode { STUDENT, ADMIN }

    public GuestSession {
        if (id == null || studentId == null || mode == null || createdAt == null) {
            throw new PlatformException(INVALID_INPUT, "A guest session requires an identity, mode and creation time.");
        }
    }

    public static GuestSession create(Mode mode) {
        return new GuestSession(UUID.randomUUID(), UUID.randomUUID(), mode, Instant.now());
    }

    public GuestSession selectMode(Mode next) {
        return next == mode ? this : new GuestSession(id, studentId, next, createdAt);
    }

    public void requireMode(Mode expected) {
        if (mode != expected) {
            throw new PlatformException(MODE_REQUIRED, "Select " + expected + " mode to use this feature.");
        }
    }
}

