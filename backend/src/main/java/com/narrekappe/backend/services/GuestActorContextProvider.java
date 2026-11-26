package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.GuestSession;
import com.narrekappe.backend.repositories.interfaces.ActorRepository;
import com.narrekappe.backend.services.interfaces.ActorContextProvider;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.SESSION_REQUIRED;

public class GuestActorContextProvider implements ActorContextProvider {
    private final ActorRepository repository;

    public GuestActorContextProvider(ActorRepository repository) {
        this.repository = repository;
    }

    @Override @Transactional
    public GuestSession select(UUID sessionId, GuestSession.Mode mode) {
        return repository.save(repository.session(sessionId, true).map(session -> session.selectMode(mode))
                .orElseGet(() -> GuestSession.create(mode)));
    }

    @Override @Transactional(readOnly = true)
    public GuestSession current(UUID sessionId) {
        return repository.session(sessionId, false)
                .orElseThrow(() -> new PlatformException(SESSION_REQUIRED, "Select Student Mode or Admin Mode first."));
    }
}

