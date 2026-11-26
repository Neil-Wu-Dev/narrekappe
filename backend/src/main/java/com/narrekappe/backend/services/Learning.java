package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.*;
import com.narrekappe.backend.services.interfaces.LearningService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public class Learning implements LearningService {
    private final ActorRepository actors;
    private final AssignmentRepository assignments;
    private final AttemptRepository attempts;
    private final LabRepository labs;

    public Learning(ActorRepository actors, AssignmentRepository assignments, AttemptRepository attempts,
                    LabRepository labs) {
        this.actors = actors;
        this.assignments = assignments;
        this.attempts = attempts;
        this.labs = labs;
    }

    @Override @Transactional
    public Attempt start(GuestSession actor, UUID assignmentId) {
        var current = actors.session(actor.id(), true)
                .orElseThrow(() -> new PlatformException(SESSION_REQUIRED, "Select Student Mode first."));
        current.requireMode(GuestSession.Mode.STUDENT);
        return attempts.existing(actor.studentId(), assignmentId).orElseGet(() -> {
            var assignment = assignments.assignment(assignmentId, false)
                    .orElseThrow(() -> new PlatformException(NOT_FOUND, "Assignment was not found."));
            return attempts.save(Attempt.start(actor.studentId(), assignment));
        });
    }

    @Override @Transactional(readOnly = true)
    public Attempt get(GuestSession actor, UUID attemptId) {
        return ownedBy(actor, attemptId, false);
    }

    @Override @Transactional
    public Attempt submit(GuestSession actor, UUID attemptId, Attempt.Submission submission) {
        var attempt = ownedBy(actor, attemptId, true);
        if (attempt.completed()) return attempt;
        var lab = attempt.requiresLab() ? labs.lab(attemptId) : null;
        return attempts.save(attempt.submit(submission, lab));
    }

    @Override @Transactional(readOnly = true)
    public Progress progress(GuestSession actor) {
        actor.requireMode(GuestSession.Mode.STUDENT);
        var completedAndActive = attempts.attempts(actor.studentId());
        return new Progress(actor.studentId(), publishedIds(), completedAndActive);
    }

    @Override @Transactional(readOnly = true)
    public List<Progress> groupProgress(GuestSession actor) {
        actor.requireMode(GuestSession.Mode.ADMIN);
        var byStudent = attempts.attempts().stream().collect(Collectors.groupingBy(Attempt::studentId));
        var published = publishedIds();
        return actors.students().stream()
                .filter(session -> session.mode() == GuestSession.Mode.STUDENT || byStudent.containsKey(session.studentId()))
                .map(session -> new Progress(session.studentId(), published, byStudent.getOrDefault(session.studentId(), List.of())))
                .toList();
    }

    private Set<UUID> publishedIds() {
        return assignments.assignments(true).stream().map(Assignment::id).collect(Collectors.toUnmodifiableSet());
    }

    private Attempt ownedBy(GuestSession actor, UUID attemptId, boolean lock) {
        actor.requireMode(GuestSession.Mode.STUDENT);
        return attempts.attempt(attemptId, lock).filter(attempt -> attempt.belongsTo(actor))
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Attempt was not found."));
    }
}

