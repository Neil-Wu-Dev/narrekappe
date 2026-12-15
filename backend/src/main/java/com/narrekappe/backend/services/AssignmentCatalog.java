package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.AssignmentRepository;
import com.narrekappe.backend.services.interfaces.CatalogService;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.NOT_FOUND;
import static com.narrekappe.backend.models.Account.Role.*;

public class AssignmentCatalog implements CatalogService {
    private final AssignmentRepository repository;
    private final WorkspaceAccess access;

    public AssignmentCatalog(AssignmentRepository repository, WorkspaceAccess access) {
        this.repository = repository;
        this.access = access;
    }

    @Override @Transactional(readOnly = true)
    public List<Assignment> list(Workspace.Context actor, boolean management) {
        return repository.assignments(access.require(actor, management ? ADMIN : STUDENT, false).id(), !management);
    }

    @Override @Transactional
    public Assignment create(Workspace.Context actor, Assignment.Edit edit) {
        return repository.save(access.require(actor, ADMIN, false).id(), Assignment.create(edit));
    }

    @Override @Transactional
    public Assignment revise(Workspace.Context actor, UUID id, UUID expectedRevision, Assignment.Edit edit) {
        var scope = access.require(actor, ADMIN, false).id();
        return repository.save(scope, getForUpdate(scope, id).revise(expectedRevision, edit));
    }

    @Override @Transactional
    public Assignment archive(Workspace.Context actor, UUID id, UUID expectedRevision) {
        var scope = access.require(actor, ADMIN, false).id();
        var current = getForUpdate(scope, id);
        var archived = current.archive(expectedRevision);
        return archived == current ? current : repository.save(scope, archived);
    }

    private Assignment getForUpdate(UUID scope, UUID id) {
        return repository.assignment(scope, id, true)
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Assignment was not found."));
    }
}
