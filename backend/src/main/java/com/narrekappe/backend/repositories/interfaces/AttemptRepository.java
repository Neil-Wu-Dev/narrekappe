package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.Attempt;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AttemptRepository {
    Optional<Attempt> attempt(UUID workspaceId, UUID id, boolean lock);
    Optional<Attempt> existing(UUID workspaceId, UUID studentId, UUID assignmentId);
    List<Attempt> attempts(UUID workspaceId, UUID studentId);
    List<Attempt> attempts(UUID workspaceId);
    Set<String> labIdentifiers(UUID workspaceId);
    List<UUID> openLabIds(UUID workspaceId, UUID studentId);
    boolean hasOpenLabs(UUID workspaceId);
    Attempt save(Attempt attempt);
}
