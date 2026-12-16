package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record Attempt(UUID id, UUID studentId, Assignment assignment, Instant startedAt,
                      Instant completedAt, Integer score, Map<UUID, String> answers) {
    public Attempt {
        if (id == null || studentId == null || assignment == null || startedAt == null) {
            throw new PlatformException(INVALID_INPUT, "An attempt requires an identity, student, assignment and start time.");
        }
        answers = validAnswers(answers);
        if (completedAt == null || assignment.requiresLab()) {
            if (score != null || !answers.isEmpty()) {
                throw new PlatformException(INVALID_INPUT, "Only a completed theory attempt can have a score and answers.");
            }
        } else if (score == null || score != assignment.grade(answers)) {
            throw new PlatformException(INVALID_INPUT, "A completed theory attempt needs valid answers and their matching score.");
        }
        if (completedAt != null && completedAt.isBefore(startedAt)) {
            throw new PlatformException(INVALID_INPUT, "An attempt cannot complete before it starts.");
        }
    }

    public static Attempt start(UUID studentId, Assignment assignment) {
        if (assignment == null) throw new PlatformException(INVALID_INPUT, "Select an assignment to start an attempt.");
        if (!assignment.published()) {
            throw new PlatformException(CONFLICT, "This assignment is no longer published.");
        }
        return new Attempt(UUID.randomUUID(), studentId, assignment, Instant.now(), null, null, Map.of());
    }

    public boolean completed() {
        return completedAt != null;
    }

    public boolean requiresLab() {
        return assignment.requiresLab();
    }

    public boolean belongsTo(Workspace.Context actor) {
        return studentId.equals(actor.account().id());
    }

    public boolean labVisibleTo(Workspace.Context actor) {
        return requiresLab() && (actor.account().role() == Account.Role.ADMIN || belongsTo(actor));
    }

    LabSession.Launch launch() {
        if (!requiresLab() || completed()) {
            throw new PlatformException(CONFLICT, "This lab action is unavailable in the current state.");
        }
        return new LabSession.Launch(id, studentId, assignment.templateId());
    }

    public Integer maximumScore() {
        return requiresLab() ? null : assignment.maximumScore();
    }

    public List<QuestionResult> results() {
        if (!completed() || requiresLab()) return List.of();
        return assignment.questions().stream().map(question -> new QuestionResult(question.id(),
                question.correctAnswer(), question.grade(answers.get(question.id())))).toList();
    }

    public record QuestionResult(UUID questionId, String correctAnswer, int earnedPoints) {
        public boolean correct() { return earnedPoints > 0; }
    }

    public Attempt submit(Submission submission, LabRecord lab) {
        if (completed()) return this;
        if (submission == null) throw new PlatformException(INVALID_INPUT, "Provide a submission.");
        if (requiresLab()) {
            if (lab == null || !id.equals(lab.attemptId()) || !lab.confirmsStopped()) {
                throw new PlatformException(CONFLICT, "Stop the lab and wait for it to report Stopped before completing.");
            }
            if (!submission.manualCompletion() || !submission.answers().isEmpty()) {
                throw new PlatformException(INVALID_INPUT, "Confirm practical completion manually.");
            }
            return new Attempt(id, studentId, assignment, startedAt, Instant.now(), null, Map.of());
        }
        if (submission.manualCompletion()) {
            throw new PlatformException(INVALID_INPUT, "Submit a valid answer for every question.");
        }
        return new Attempt(id, studentId, assignment, startedAt, Instant.now(),
                assignment.grade(submission.answers()), submission.answers());
    }

    private static Map<UUID, String> validAnswers(Map<UUID, String> answers) {
        if (answers == null || answers.entrySet().stream().anyMatch(entry -> entry.getKey() == null || entry.getValue() == null)) {
            throw new PlatformException(INVALID_INPUT, "Provide a valid set of answers.");
        }
        return Map.copyOf(answers);
    }

    public record Submission(Map<UUID, String> answers, boolean manualCompletion) {
        public Submission {
            answers = validAnswers(answers);
        }
    }
}

