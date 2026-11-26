package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.Assignment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository {
    Optional<Assignment> assignment(UUID id, boolean lock);
    List<Assignment> assignments(boolean publishedOnly);
    Assignment save(Assignment assignment);
}

