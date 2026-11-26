package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.Assignment;
import com.narrekappe.backend.models.GuestSession;
import com.narrekappe.backend.repositories.interfaces.AssignmentRepository;
import com.narrekappe.backend.services.interfaces.CatalogService;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.NOT_FOUND;

public class AssignmentCatalog implements CatalogService {
    private final AssignmentRepository repository;

    public AssignmentCatalog(AssignmentRepository repository) {
        this.repository = repository;
    }

    @Override @Transactional(readOnly = true)
    public List<Assignment> list(GuestSession actor, boolean management) {
        actor.requireMode(management ? GuestSession.Mode.ADMIN : GuestSession.Mode.STUDENT);
        return repository.assignments(!management);
    }

    @Override @Transactional
    public Assignment create(GuestSession actor, Assignment.Edit edit) {
        actor.requireMode(GuestSession.Mode.ADMIN);
        return repository.save(Assignment.create(edit));
    }

    @Override @Transactional
    public Assignment revise(GuestSession actor, UUID id, UUID expectedRevision, Assignment.Edit edit) {
        actor.requireMode(GuestSession.Mode.ADMIN);
        return repository.save(getForUpdate(id).revise(expectedRevision, edit));
    }

    @Override @Transactional
    public Assignment archive(GuestSession actor, UUID id, UUID expectedRevision) {
        actor.requireMode(GuestSession.Mode.ADMIN);
        var current = getForUpdate(id);
        var archived = current.archive(expectedRevision);
        return archived == current ? current : repository.save(archived);
    }

    private Assignment getForUpdate(UUID id) {
        return repository.assignment(id, true)
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Assignment was not found."));
    }
}

