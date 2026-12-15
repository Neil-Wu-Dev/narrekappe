package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.Assignment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository {
    Optional<Assignment> assignment(UUID workspaceId, UUID id, boolean lock);
    List<Assignment> assignments(UUID workspaceId, boolean publishedOnly);
    Assignment save(UUID workspaceId, Assignment assignment);
}
