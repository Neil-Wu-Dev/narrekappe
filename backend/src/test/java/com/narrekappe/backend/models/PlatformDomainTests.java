package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.narrekappe.backend.exceptions.PlatformException.Code.CONFLICT;
import static com.narrekappe.backend.exceptions.PlatformException.Code.ORCHESTRATOR_INVALID_RESPONSE;
import static org.junit.jupiter.api.Assertions.*;

class PlatformDomainTests {
    @Test
    void rejectsInvalidTimeOrPublishedTheoryWithoutQuestions() {
        assertThrows(PlatformException.class, () -> Assignment.create(theory(5, true, List.of(question(null)))));
        assertThrows(PlatformException.class, () -> Assignment.create(theory(1441, true, List.of(question(null)))));
        assertThrows(PlatformException.class, () -> Assignment.create(theory(6, true, List.of())));
    }

    @Test
    void revisesQuestionCollectionAtomicallyAndKeepsTheAttemptRevision() {
        var original = Assignment.create(theory(12, true, List.of(question(null), question(null))));
        var first = original.questions().get(0);
        var removed = original.questions().get(1).id();
        var attempt = Attempt.start(UUID.randomUUID(), original);
        var newQuestionId = UUID.randomUUID();
        var changed = new Question.Edit(first.id(), "Which accounts are unsafe to share?", first.type(),
                first.options(), "Personal accounts", 5);
        var revised = original.revise(original.revisionId(), theory(12, true, List.of(question(newQuestionId), changed)));

        assertEquals(original.id(), revised.id());
        assertNotEquals(original.revisionId(), revised.revisionId());
        assertEquals(List.of(newQuestionId, first.id()), revised.questions().stream().map(Question::id).toList());
        assertTrue(revised.questions().stream().noneMatch(question -> question.id().equals(removed)));
        assertEquals("Personal accounts", revised.questions().get(1).correctAnswer());
        assertEquals(5, revised.questions().get(1).points());
        assertEquals(CONFLICT, assertThrows(PlatformException.class,
                () -> revised.revise(original.revisionId(), theory(12, true, List.of(changed)))).code());
        assertThrows(PlatformException.class,
                () -> revised.revise(revised.revisionId(), theory(12, true, List.of(changed, changed))));
        assertThrows(PlatformException.class,
                () -> revised.revise(revised.revisionId(), theory(12, true, List.of())));

        var answers = new Attempt.Submission(Map.of(first.id(), "Dedicated accounts", removed, "Dedicated accounts"), false);
        assertEquals(6, attempt.submit(answers, null).score());
        var archived = revised.archive(revised.revisionId());
        assertFalse(archived.published());
        assertEquals(revised.questions(), archived.questions());
        assertSame(archived, archived.archive(archived.revisionId()));
    }

    @Test
    void enforcesQuestionOptionsAndMakesTheorySubmissionIdempotent() {
        assertThrows(PlatformException.class, () ->
                new Question(UUID.randomUUID(), "What should a defender use?", Question.Type.MULTIPLE_CHOICE,
                        List.of("Personal accounts", "Dedicated accounts"), "Shared accounts", 3));
        var assignment = Assignment.create(theory(12, true, List.of(question(null))));
        var id = assignment.questions().get(0).id();
        var attempt = Attempt.start(UUID.randomUUID(), assignment);
        assertThrows(PlatformException.class, () -> attempt.submit(new Attempt.Submission(Map.of(), false), null));
        var complete = attempt.submit(new Attempt.Submission(Map.of(id, "Dedicated accounts"), false), null);
        assertTrue(complete.completed());
        assertEquals(3, complete.score());
        assertEquals(complete, complete.submit(new Attempt.Submission(Map.of(id, "Personal accounts"), false), null));
    }

    @Test
    void labControlsProtectConnectionsAndIgnoreStaleCommands() {
        var link = URI.create("https://training.example.invalid/connect");
        var student = new LabSession.StudentVm(LabSession.StudentStatus.RUNNING, null);
        var target = new LabSession.TargetVm(LabSession.TargetStatus.RUNNING);
        var id = UUID.randomUUID();
        var lab = new LabSession(id.toString(), "slot", LabSession.Status.READY, student, target, link);
        assertThrows(PlatformException.class, () -> new LabSession(
                id.toString(), "slot", LabSession.Status.READY, student, target, URI.create("http://training.example.invalid")));
        var resetting = new LabSession(id.toString(), null, LabSession.Status.RESETTING, null,
                new LabSession.TargetVm(LabSession.TargetStatus.RESETTING), null);
        var record = new LabRecord(id, lab, null, null);
        assertEquals(link, record.connectUrl());
        assertFalse(record.canStart());
        var claimed = record.claim(LabSession.Operation.RESET);
        assertNull(claimed.connectUrl());
        assertThrows(PlatformException.class, () -> claimed.claim(LabSession.Operation.RESET));
        assertSame(claimed, claimed.observe(lab));

        var stale = new LabSession.Command(id, UUID.randomUUID(), LabSession.Operation.RESET);
        assertSame(claimed, claimed.accept(stale, resetting));
        assertSame(claimed, claimed.reject(stale));
        var updated = claimed.observe(resetting);
        assertNull(updated.pending());
        assertNull(updated.connectUrl());
        assertEquals(lab.slotId(), updated.session().slotId());
        assertEquals(student, updated.session().studentVM());

        var unrelated = new LabSession(UUID.randomUUID().toString(), null, LabSession.Status.STOPPED, null, null, null);
        assertEquals(ORCHESTRATOR_INVALID_RESPONSE, assertThrows(PlatformException.class, () -> updated.observe(unrelated)).code());
    }

    @Test
    void practicalCompletionNeedsConfirmationFromThatAttemptWithoutPendingCommands() {
        var assignment = Assignment.create(new Assignment.Edit("Practical exercise", "Mission", "", "Defense",
                Assignment.Difficulty.MEDIUM, Assignment.Type.PRACTICAL, 30, "template", true, List.of()));
        var student = new Account(UUID.randomUUID(), "Student", "student@example.invalid", Account.Role.STUDENT);
        var actor = new Workspace.Context(student, UUID.randomUUID());
        var attempt = Attempt.start(student.id(), assignment);
        var stopped = new LabSession(attempt.id().toString(), "slot", LabSession.Status.STOPPED, null, null, null);
        var lab = new LabRecord(attempt.id(), stopped, null, null);
        var submission = new Attempt.Submission(Map.of(), true);
        assertThrows(PlatformException.class, () -> attempt.submit(submission, null));

        var start = lab.claim(LabSession.Operation.START);
        assertEquals(student.id(), start.dispatch(attempt, actor).launch().studentId());
        assertThrows(PlatformException.class, () -> attempt.submit(submission, start));
        var complete = attempt.submit(submission, lab);
        assertFalse(complete.completedAt().isBefore(attempt.startedAt()));
        assertNull(complete.score());
        assertThrows(PlatformException.class, () -> start.dispatch(complete, actor));
    }

    @Test
    void progressCountsArchivedWorkAndRejectsAttemptsFromOtherStudents() {
        var actor = new Account(UUID.randomUUID(), "Student", "student@example.invalid", Account.Role.STUDENT);
        assertEquals(actor.id(), actor.rename("Renamed Student").id());
        assertThrows(PlatformException.class, () -> actor.requireRole(Account.Role.ADMIN));
        var assignment = Assignment.create(theory(12, true, List.of(question(null))));
        var attempted = Attempt.start(actor.id(), assignment);
        var published = Assignment.create(theory(12, true, List.of(question(null))));
        var progress = new Progress(actor.id(), List.of(published), List.of(attempted));
        assertEquals(2, progress.total());
        assertEquals(1, progress.inProgress());
        assertEquals(0, progress.completed());
        assertThrows(PlatformException.class, () -> new Progress(UUID.randomUUID(), List.of(), List.of(attempted)));
    }

    @Test
    void membershipDoesNotReactivateBeforeLabCleanup() {
        var active = new Workspace.Membership(UUID.randomUUID(), UUID.randomUUID(), null, false);
        assertThrows(PlatformException.class, active::reactivate);
        var removed = active.revoke(true);
        assertFalse(removed.active());
        assertThrows(PlatformException.class, removed::reactivate);
        assertEquals(active, removed.finishCleanup().reactivate());
    }

    @Test
    void infrastructureSnapshotsValidateAndProtectTheirContents() {
        var status = new LabSession("attempt", "slot", LabSession.Status.READY,
                new LabSession.StudentVm(LabSession.StudentStatus.RUNNING, 25),
                new LabSession.TargetVm(LabSession.TargetStatus.RUNNING), null);
        var slots = new TrainingEnvironment.Slots(30, 1, 29);
        var server = new TrainingEnvironment.Server(45, 60, 35);
        var labList = new ArrayList<>(List.of(status));
        var environment = new TrainingEnvironment(slots, server, labList);
        labList.clear();
        assertEquals(List.of(status), environment.labs());
        assertThrows(PlatformException.class, () -> new LabSession.StudentVm(LabSession.StudentStatus.RUNNING, 101));
        assertThrows(PlatformException.class, () -> new TrainingEnvironment(slots, server,
                List.of(new LabSession("attempt", "slot", LabSession.Status.READY, null, status.targetVM(), null))));
        var alert = new InfrastructureAlert("alert", status.attemptId(), status.slotId(), "platform", "vm_error", "VM error");
        assertTrue(alert.belongsToLab(status.attemptId()));
        assertFalse(alert.belongsToLab(null));
        assertThrows(PlatformException.class,
                () -> new InfrastructureAlert("alert", null, null, "platform", "vm_error", " "));
    }

    private Question.Edit question(UUID id) {
        return new Question.Edit(id, "What type of account should a defender use?",
                Question.Type.MULTIPLE_CHOICE, List.of("Personal accounts", "Dedicated accounts"), "Dedicated accounts", 3);
    }

    private Assignment.Edit theory(int minutes, boolean published, List<Question.Edit> questions) {
        return new Assignment.Edit("Access Management", "Mission", "", "Defense", Assignment.Difficulty.EASY,
                Assignment.Type.THEORY, minutes, null, published, questions);
    }
}

