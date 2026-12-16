package com.narrekappe.backend.services;

import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.repositories.interfaces.IdentityRepository;

public final class WorkspaceAccess {
    private final IdentityRepository identity;

    public WorkspaceAccess(IdentityRepository identity) { this.identity = identity; }

    public Workspace require(Workspace.Context actor, Account.Role role, boolean mutation) {
        actor.requireRole(role);
        var workspace = identity.workspace(actor.workspaceId()).orElseThrow(Workspace::inaccessible);
        if (role == Account.Role.ADMIN) {
            workspace.requireOwner(actor.account());
        }
        if (mutation && !identity.lockWorkspace(workspace.id(), role == Account.Role.ADMIN)) {
            throw Workspace.inaccessible();
        }
        if (role == Account.Role.STUDENT) {
            identity.membership(workspace.id(), actor.account().id(), mutation)
                    .filter(Workspace.Membership::active).orElseThrow(Workspace::inaccessible);
        }
        return workspace;
    }
}
