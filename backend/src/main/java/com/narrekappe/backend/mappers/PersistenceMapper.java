package com.narrekappe.backend.mappers;

import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.persistence.Rows;
import java.util.UUID;

public final class PersistenceMapper {
    public GuestSession guest(Rows.Guest row) {
        return new GuestSession(row.id, row.studentId, row.mode, row.createdAt);
    }

    public void guest(GuestSession model, Rows.Guest row) {
        row.id = model.id();
        row.studentId = model.studentId();
        row.mode = model.mode();
        row.createdAt = model.createdAt();
    }

    public Assignment assignment(Rows.Revision row) {
        return new Assignment(row.assignmentId, row.id, row.title, row.description, row.material,
                row.topic, row.difficulty, row.kind, row.estimatedMinutes, row.templateId, row.published,
                row.questions.stream().map(q -> new Question(q.questionKey, q.prompt, q.kind,
                        q.options, q.correctAnswer, q.points)).toList());
    }

    public Rows.Revision revision(Assignment model) {
        var row = new Rows.Revision();
        row.id = model.revisionId();
        row.assignmentId = model.id();
        row.title = model.title();
        row.description = model.description();
        row.material = model.material();
        row.topic = model.topic();
        row.difficulty = model.difficulty();
        row.kind = model.type();
        row.estimatedMinutes = model.estimatedMinutes();
        row.templateId = model.templateId();
        row.published = model.published();
        for (Question question : model.questions()) {
            var q = new Rows.QuestionRow();
            q.id = UUID.randomUUID();
            q.revision = row;
            q.questionKey = question.id();
            q.position = row.questions.size();
            q.prompt = question.prompt();
            q.kind = question.type();
            q.correctAnswer = question.correctAnswer();
            q.points = question.points();
            q.options.addAll(question.options());
            row.questions.add(q);
        }
        return row;
    }

    public Attempt attempt(Rows.AttemptRow row) {
        return new Attempt(row.id, row.studentId, assignment(row.revision), row.startedAt,
                row.completedAt, row.score, row.answers);
    }

    public void attempt(Attempt model, Rows.AttemptRow row) {
        row.id = model.id();
        row.studentId = model.studentId();
        row.assignmentId = model.assignment().id();
        row.startedAt = model.startedAt();
        row.completedAt = model.completedAt();
        row.score = model.score();
        row.answers.clear();
        row.answers.putAll(model.answers());
    }

    public LabRecord lab(Rows.Lab row) {
        var session = row.labStatus == null ? null : new LabSession(row.attemptId.toString(), row.slotId,
                row.labStatus, row.studentStatus == null ? null : new LabSession.StudentVm(row.studentStatus, null),
                row.targetStatus == null ? null : new LabSession.TargetVm(row.targetStatus), null);
        return new LabRecord(row.attemptId, session, row.pendingOperation, row.commandId);
    }

    public void lab(LabRecord model, Rows.Lab row) {
        row.attemptId = model.attemptId();
        row.pendingOperation = model.pending();
        row.commandId = model.commandId();
        var lab = model.session();
        row.slotId = lab == null ? null : lab.slotId();
        row.labStatus = lab == null ? null : lab.labStatus();
        row.studentStatus = lab == null || lab.studentVM() == null ? null : lab.studentVM().status();
        row.targetStatus = lab == null || lab.targetVM() == null ? null : lab.targetVM().status();
    }
}

