package com.narrekappe.backend.services;

import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.repositories.interfaces.IdentityRepository;

public final class WorkspaceAccess {
    private final IdentityRepository identity;

    public WorkspaceAccess(IdentityRepository identity) { this.identity = identity; }

    public Workspace require(Workspace.Context actor, Account.Role role, boolean lockMembership) {
        actor.requireRole(role);
        var workspace = identity.workspace(actor.workspaceId()).orElseThrow(Workspace::inaccessible);
        if (role == Account.Role.ADMIN) {
            workspace.requireOwner(actor.account());
        } else {
            identity.membership(workspace.id(), actor.account().id(), lockMembership)
                    .filter(Workspace.Membership::active).orElseThrow(Workspace::inaccessible);
        }
        return workspace;
    }
}
