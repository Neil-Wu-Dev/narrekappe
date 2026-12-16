package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.AssignmentRepository;
import com.narrekappe.backend.services.interfaces.CatalogService;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;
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
        var scope = access.require(actor, ADMIN, true).id();
        return save(scope, Assignment.create(edit));
    }

    @Override @Transactional
    public Assignment revise(Workspace.Context actor, UUID id, UUID expectedRevision, Assignment.Edit edit) {
        var scope = access.require(actor, ADMIN, true).id();
        return save(scope, getForUpdate(scope, id).revise(expectedRevision, edit));
    }

    @Override @Transactional
    public Assignment archive(Workspace.Context actor, UUID id, UUID expectedRevision) {
        var scope = access.require(actor, ADMIN, true).id();
        var current = getForUpdate(scope, id);
        var archived = current.archive(expectedRevision);
        return archived == current ? current : repository.save(scope, archived);
    }

    @Override @Transactional
    public void delete(Workspace.Context actor, UUID id, UUID expectedRevision) {
        var scope = access.require(actor, ADMIN, true).id();
        var assignment = getForUpdate(scope, id);
        assignment.requireRevision(expectedRevision);
        repository.retire(scope, assignment);
    }

    @Override @Transactional(readOnly = true)
    public List<Topic> topics(Workspace.Context actor) {
        return repository.topics(access.require(actor, ADMIN, false).id());
    }

    @Override @Transactional
    public Topic addTopic(Workspace.Context actor, Topic topic) {
        if (!repository.addTopic(access.require(actor, ADMIN, true).id(), topic)) {
            throw new PlatformException(CONFLICT, "A topic with this name already exists in this workspace.");
        }
        return topic;
    }

    @Override @Transactional
    public void removeTopic(Workspace.Context actor, Topic topic) {
        var scope = access.require(actor, ADMIN, true).id();
        if (repository.topicInUse(scope, topic)) {
            throw new PlatformException(CONFLICT, "This topic is used by assignments. Change their topic or delete the assignments first.");
        }
        if (!repository.removeTopic(scope, topic)) {
            throw new PlatformException(NOT_FOUND, "Topic was not found.");
        }
    }

    private Assignment save(UUID scope, Assignment assignment) {
        if (!repository.topics(scope).contains(new Topic(assignment.topic()))) {
            throw new PlatformException(INVALID_INPUT, "Select a topic from this workspace.");
        }
        return repository.save(scope, assignment);
    }

    private Assignment getForUpdate(UUID scope, UUID id) {
        return repository.assignment(scope, id, true)
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Assignment was not found."));
    }
}
