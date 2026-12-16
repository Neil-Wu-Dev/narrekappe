package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.*;
import com.narrekappe.backend.services.interfaces.*;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;
import static com.narrekappe.backend.models.Account.Role.ADMIN;

public class WorkspaceManagement implements WorkspaceService {
    private final IdentityRepository identity;
    private final AttemptRepository attempts;
    private final WorkspaceAccess access;
    private final LabService labs;
    private final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(WorkspaceManagement.class);

    public WorkspaceManagement(IdentityRepository identity, AttemptRepository attempts, WorkspaceAccess access, LabService labs) {
        this.identity = identity;
        this.attempts = attempts;
        this.access = access;
        this.labs = labs;
    }

    @Override public List<Workspace> list(Account account) { return identity.spaces(account); }

    @Override @Transactional
    public Workspace create(Account owner, String name) {
        return identity.saveWorkspace(Workspace.create(owner, name));
    }

    @Override @Transactional
    public void delete(Workspace.Context actor) {
        var space = access.require(actor, ADMIN, true);
        space.requireDeletable(identity.pendingCount(space.id()) > 0 || attempts.hasOpenLabs(space.id()));
        identity.retireWorkspace(space, Instant.now());
    }

    @Override @Transactional
    public Workspace rename(Workspace.Context actor, String name) {
        return identity.saveWorkspace(access.require(actor, ADMIN, true).rename(actor.account(), name));
    }

    @Override @Transactional(noRollbackFor = PlatformException.class)
    public Account add(Workspace.Context actor, String email) {
        var space = access.require(actor, ADMIN, true);
        var now = Instant.now();
        if (identity.consume("student-lookup:" + actor.account().id(), now, now.plus(Duration.ofMinutes(15)), 60) > 60) {
            throw new PlatformException(TOO_MANY_REQUESTS, "Too many student lookup requests. Try again in a few minutes.");
        }
        var student = identity.student(Account.emailKey(email))
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "No registered student is available with that email."));
        var membership = identity.membership(space.id(), student.id(), true)
                .map(Workspace.Membership::reactivate)
                .orElseGet(() -> new Workspace.Membership(space.id(), student.id(), null, false));
        identity.saveMembership(membership);
        return student;
    }

    @Override @Transactional
    public Workspace.Membership remove(Workspace.Context actor, UUID studentId) {
        return revoke(access.require(actor, ADMIN, true).id(), studentId);
    }

    @Override @Transactional
    public List<Workspace.Membership> remove(Workspace.Context actor, Set<UUID> studentIds) {
        var scope = access.require(actor, ADMIN, true).id();
        return studentIds.stream().sorted().map(student -> revoke(scope, student)).toList();
    }

    private Workspace.Membership revoke(UUID scope, UUID studentId) {
        var membership = identity.membership(scope, studentId, true)
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Student membership was not found."));
        var revoked = membership.revoke(!attempts.openLabIds(scope, studentId).isEmpty());
        if (revoked != membership) identity.saveMembership(revoked);
        return revoked;
    }

    @Override public long pending(Workspace.Context actor) {
        return identity.pendingCount(access.require(actor, ADMIN, false).id());
    }

    @Override public List<Workspace.Membership> pendingCleanup() { return identity.pendingCleanup(); }

    @Override @Transactional(noRollbackFor = PlatformException.class)
    public void cleanRemovedLabs(Workspace.Membership task) {
        if (!identity.lockWorkspace(task.workspaceId(), true)) return;
        var current = identity.membership(task.workspaceId(), task.studentId(), true).orElseThrow();
        if (!current.cleanupPending() || !Objects.equals(current.removedAt(), task.removedAt())) return;
        var workspace = identity.workspace(current.workspaceId()).orElseThrow();
        var owner = identity.account(workspace.ownerId()).orElseThrow();
        var actor = new Workspace.Context(owner, workspace.id());
        for (var id : attempts.openLabIds(workspace.id(), current.studentId())) {
            try {
                labs.stopRemovedStudentLab(actor, id);
            } catch (PlatformException failure) {
                logger.debug("Offboarded lab remains pending: {}", failure.code());
            }
        }
        if (attempts.openLabIds(workspace.id(), current.studentId()).isEmpty()) {
            identity.saveMembership(current.finishCleanup());
        }
    }
}
