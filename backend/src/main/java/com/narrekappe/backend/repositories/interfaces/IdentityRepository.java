package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IdentityRepository {
    record Credential(Account account, String hash) {
        @Override public String toString() { return "Credential[redacted]"; }
    }
    boolean register(Account account, String hash);
    Optional<Credential> credential(String email);
    Optional<Account> account(UUID id);
    Optional<Account> student(String email);
    Account saveName(Account account);
    void openSession(String hash, UUID accountId, Instant expiresAt);
    Optional<Account> authenticated(String hash, Instant now);
    void closeSession(String hash);
    int consume(String bucket, Instant now, Instant expiresAt, int limit);
    void purgeExpired(Instant now);
    Workspace saveWorkspace(Workspace workspace);
    Optional<Workspace> workspace(UUID id);
    List<Workspace> spaces(Account account);
    boolean lockWorkspace(UUID id, boolean exclusive);
    void retireWorkspace(Workspace workspace, Instant deletedAt);
    long pendingCount(UUID workspaceId);
    Optional<Workspace.Membership> membership(UUID workspaceId, UUID studentId, boolean lock);
    void saveMembership(Workspace.Membership membership);
    List<Account> members(UUID workspaceId);
    List<Workspace.Membership> pendingCleanup();
}
