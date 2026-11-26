package com.narrekappe.backend.mappers;

import com.narrekappe.backend.models.*;
import com.narrekappe.backend.schemas.PlatformSchemas;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import java.util.List;
import java.util.Locale;

public final class PlatformMapper {
    public Session session(GuestSession model) {
        return new Session(model.mode(), model.mode() == GuestSession.Mode.STUDENT ? model.studentId() : null);
    }

    public Assignment.Edit assignmentEdit(AssignmentInput input) {
        return new Assignment.Edit(input.title(), input.description(), input.material(), input.topic(),
                input.difficulty(), input.type(), input.estimatedMinutes(), input.templateId(), input.published(),
                input.questions().stream().map(q -> new Question.Edit(q.id(), q.prompt(), q.type(), q.options(),
                        q.correctAnswer(), q.points())).toList());
    }

    public ManagementAssignment management(Assignment model) {
        return new ManagementAssignment(model.id(), model.revisionId(),
                new AssignmentInput(model.title(), model.description(), model.material(), model.topic(), model.difficulty(),
                        model.type(), model.estimatedMinutes(), model.templateId(), model.published(),
                        model.questions().stream().map(q -> new QuestionInput(q.id(), q.prompt(), q.type(), q.options(),
                                q.correctAnswer(), q.points())).toList()));
    }

    public AssignmentSummary summary(Assignment model) {
        return new AssignmentSummary(model.id(), model.title(), model.description(), model.topic(), model.difficulty(),
                model.type(), model.estimatedMinutes());
    }

    private StudentAssignment forStudent(Assignment model) {
        return new StudentAssignment(summary(model), model.material(), model.questions().stream()
                .map(q -> new StudentQuestion(q.id(), q.prompt(), q.type(), q.options(), q.points())).toList());
    }

    public Attempt.Submission submission(SubmitAttempt input) {
        return new Attempt.Submission(input.answers(), input.manualCompletion());
    }

    public AttemptSummary attemptSummary(Attempt model) {
        return new AttemptSummary(model.id(), summary(model.assignment()), model.startedAt(), model.completedAt(),
                model.score(), model.maximumScore());
    }

    public AttemptView attempt(Attempt model) {
        return new AttemptView(attemptSummary(model), forStudent(model.assignment()), model.answers());
    }

    public ProgressView progress(Progress model) {
        return new ProgressView(model.studentId(), model.total(), model.completed(), model.inProgress(),
                model.attempts().stream().map(this::attemptSummary).toList());
    }

    public PlatformSchemas.LabView lab(LabRecord model) {
        var lab = model.session();
        var connectUrl = model.connectUrl();
        return new PlatformSchemas.LabView(lab == null ? null : lab.slotId(),
                lab == null ? null : wire(lab.labStatus()),
                lab == null || lab.studentVM() == null ? null : wire(lab.studentVM().status()),
                lab == null || lab.targetVM() == null ? null : wire(lab.targetVM().status()),
                connectUrl == null ? null : connectUrl.toString(),
                wire(model.pending()), model.canStart(), model.canStop(), model.canReset());
    }

    public Monitoring monitoring(TrainingEnvironment model) {
        var slots = model.slots();
        var server = model.server();
        return new Monitoring(new Slots(slots.total(), slots.used(), slots.free()),
                new Server(server.cpu(), server.ram(), server.storage()), model.labs().stream()
                .map(lab -> new MonitoredLab(lab.attemptId(), lab.slotId(), wire(lab.labStatus()),
                        new StudentVm(wire(lab.studentVM().status()), lab.studentVM().cpu()),
                        new TargetVm(wire(lab.targetVM().status())))).toList());
    }

    public Alerts alerts(List<InfrastructureAlert> models) {
        return new Alerts(models.stream().map(a -> new Alert(a.alertId(), a.attemptId(), a.slotId(), a.source(),
                a.type(), a.message())).toList());
    }

    private static String wire(Enum<?> value) {
        return value == null ? null : value.name().toLowerCase(Locale.ROOT);
    }
}

