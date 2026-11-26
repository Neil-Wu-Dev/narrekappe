package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.GuestSession;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActorRepository {
    Optional<GuestSession> session(UUID id, boolean lock);
    List<GuestSession> students();
    GuestSession save(GuestSession session);
}

