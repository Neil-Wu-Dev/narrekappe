package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.Attempt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttemptRepository {
    Optional<Attempt> attempt(UUID id, boolean lock);
    Optional<Attempt> existing(UUID studentId, UUID assignmentId);
    List<Attempt> attempts(UUID studentId);
    List<Attempt> attempts();
    Attempt save(Attempt attempt);
}

