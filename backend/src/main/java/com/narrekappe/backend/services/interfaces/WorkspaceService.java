package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import java.util.List;
import java.util.UUID;
import java.util.Set;

public interface WorkspaceService {
    List<Workspace> list(Account account);
    Workspace create(Account owner, String name);
    void delete(Workspace.Context actor);
    Workspace rename(Workspace.Context actor, String name);
    Account add(Workspace.Context actor, String email);
    Workspace.Membership remove(Workspace.Context actor, UUID studentId);
    List<Workspace.Membership> remove(Workspace.Context actor, Set<UUID> studentIds);
    long pending(Workspace.Context actor);
    void cleanRemovedLabs(Workspace.Membership task);
    List<Workspace.Membership> pendingCleanup();
}
