package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import java.util.List;
import java.util.UUID;

public interface WorkspaceService {
    List<Workspace> list(Account account);
    Workspace rename(Workspace.Context actor, String name);
    Account add(Workspace.Context actor, String email);
    Workspace.Membership remove(Workspace.Context actor, UUID studentId);
    long pending(Workspace.Context actor);
    void cleanRemovedLabs(Workspace.Membership task);
    List<Workspace.Membership> pendingCleanup();
}
