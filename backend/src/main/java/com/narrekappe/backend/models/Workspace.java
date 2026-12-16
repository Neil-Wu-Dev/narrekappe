package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.time.Instant;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record Workspace(UUID id, UUID ownerId, String name, String ownerName) {
    public static Workspace initialize(Account owner) {
        return create(owner, "My Workspace");
    }

    public static Workspace create(Account owner, String name) {
        owner.requireRole(Account.Role.ADMIN);
        return new Workspace(UUID.randomUUID(), owner.id(), Account.validName(name), owner.name());
    }

    public Workspace rename(Account owner, String updated) {
        requireOwner(owner);
        return new Workspace(id, ownerId, Account.validName(updated), ownerName);
    }

    public void requireOwner(Account actor) {
        actor.requireRole(Account.Role.ADMIN);
        if (!ownerId.equals(actor.id())) throw inaccessible();
    }

    public void requireDeletable(boolean hasActiveLabs) {
        if (hasActiveLabs) throw new PlatformException(CONFLICT,
                "Stop all workspace labs and wait for pending lab cleanup before deleting this workspace.");
    }

    public static PlatformException inaccessible() {
        return new PlatformException(NOT_FOUND, "Learning space was not found or is no longer accessible.");
    }

    public record Context(Account account, UUID workspaceId) {
        public void requireRole(Account.Role role) { account.requireRole(role); }
    }

    public record Membership(UUID workspaceId, UUID studentId, Instant removedAt, boolean cleanupPending) {
        public boolean active() { return removedAt == null; }

        public Membership revoke(boolean hasLabWork) {
            return active() ? new Membership(workspaceId, studentId, Instant.now(), hasLabWork) : this;
        }

        public Membership reactivate() {
            if (active()) throw new PlatformException(CONFLICT, "This student is already in your workspace.");
            if (cleanupPending) throw new PlatformException(CONFLICT, "Wait for the student's lab cleanup to finish before re-adding them.");
            return new Membership(workspaceId, studentId, null, false);
        }

        public Membership finishCleanup() {
            return new Membership(workspaceId, studentId, removedAt, false);
        }
    }

    public record Student(Account profile, Progress progress) {}
}
