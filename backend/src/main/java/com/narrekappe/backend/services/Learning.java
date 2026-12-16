package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.*;
import com.narrekappe.backend.services.interfaces.LearningService;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.NOT_FOUND;
import static com.narrekappe.backend.models.Account.Role.*;

public class Learning implements LearningService {
    private final IdentityRepository identity;
    private final WorkspaceAccess access;
    private final AssignmentRepository assignments;
    private final AttemptRepository attempts;
    private final LabRepository labs;

    public Learning(IdentityRepository identity, WorkspaceAccess access, AssignmentRepository assignments,
                    AttemptRepository attempts, LabRepository labs) {
        this.identity = identity;
        this.access = access;
        this.assignments = assignments;
        this.attempts = attempts;
        this.labs = labs;
    }

    @Override @Transactional
    public Attempt start(Workspace.Context actor, UUID assignmentId) {
        var scope = access.require(actor, STUDENT, true).id();
        var student = actor.account().id();
        return attempts.existing(scope, student, assignmentId)
                .orElseGet(() -> {
                    var assignment = assignments.assignment(scope, assignmentId, false)
                            .orElseThrow(() -> new PlatformException(NOT_FOUND, "Assignment was not found."));
                    return attempts.save(Attempt.start(student, assignment));
                });
    }

    @Override @Transactional(readOnly = true)
    public Attempt get(Workspace.Context actor, UUID attemptId) {
        return ownedBy(actor, attemptId, false);
    }

    @Override @Transactional(readOnly = true)
    public Attempt review(Workspace.Context actor, UUID attemptId) {
        var scope = access.require(actor, ADMIN, false).id();
        return attempts.attempt(scope, attemptId, false).filter(Attempt::completed)
                .filter(attempt -> identity.membership(scope, attempt.studentId(), false)
                        .filter(Workspace.Membership::active).isPresent())
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Completed attempt was not found."));
    }

    @Override @Transactional
    public Attempt submit(Workspace.Context actor, UUID attemptId, Attempt.Submission submission) {
        var attempt = ownedBy(actor, attemptId, true);
        if (attempt.completed()) return attempt;
        var lab = attempt.requiresLab() ? labs.lab(attemptId) : null;
        return attempts.save(attempt.submit(submission, lab));
    }

    @Override @Transactional(readOnly = true)
    public Progress progress(Workspace.Context actor) {
        var scope = access.require(actor, STUDENT, false).id();
        var id = actor.account().id();
        return new Progress(id, assignments.assignments(scope, true), attempts.attempts(scope, id));
    }

    @Override @Transactional(readOnly = true)
    public List<Workspace.Student> groupProgress(Workspace.Context actor) {
        UUID scope = access.require(actor, ADMIN, false).id();
        var byStudent = attempts.attempts(scope).stream().collect(Collectors.groupingBy(Attempt::studentId));
        var published = assignments.assignments(scope, true);
        return identity.members(scope).stream().map(account -> new Workspace.Student(account,
                new Progress(account.id(), published, byStudent.getOrDefault(account.id(), List.of())))).toList();
    }

    private Attempt ownedBy(Workspace.Context actor, UUID attemptId, boolean lock) {
        var scope = access.require(actor, STUDENT, lock).id();
        return attempts.attempt(scope, attemptId, lock).filter(attempt -> attempt.belongsTo(actor))
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Attempt was not found."));
    }
}
