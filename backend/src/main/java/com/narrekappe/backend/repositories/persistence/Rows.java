package com.narrekappe.backend.repositories.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.persistence.*;
import com.narrekappe.backend.models.Assignment;
import com.narrekappe.backend.models.GuestSession;
import com.narrekappe.backend.models.Question;
import com.narrekappe.backend.models.LabSession;

public final class Rows {
    private Rows() {}

    @Entity(name = "GuestRow")
    @Table(name = "guest_session")
    public static class Guest {
        @Id public UUID id;
        public UUID studentId;
        @Enumerated(EnumType.STRING) public GuestSession.Mode mode;
        public Instant createdAt;
    }

    @Entity(name = "AssignmentRow")
    @Table(name = "assignment")
    public static class CatalogEntry {
        @Id public UUID id;
        public UUID currentRevisionId;
    }

    @Entity(name = "RevisionRow")
    @Table(name = "assignment_revision")
    public static class Revision {
        @Id public UUID id;
        public UUID assignmentId;
        public String title;
        @Column(columnDefinition = "text") public String description;
        @Column(columnDefinition = "text") public String material;
        public String topic;
        @Enumerated(EnumType.STRING) public Assignment.Difficulty difficulty;
        @Enumerated(EnumType.STRING) public Assignment.Type kind;
        public int estimatedMinutes;
        public String templateId;
        public boolean published;
        @OneToMany(mappedBy = "revision", cascade = CascadeType.PERSIST)
        @OrderBy("position")
        public List<QuestionRow> questions = new ArrayList<>();
    }

    @Entity(name = "QuestionRow")
    @Table(name = "question")
    public static class QuestionRow {
        @Id public UUID id;
        @ManyToOne @JoinColumn(name = "revision_id") public Revision revision;
        public UUID questionKey;
        public int position;
        @Column(columnDefinition = "text") public String prompt;
        @Enumerated(EnumType.STRING) public Question.Type kind;
        @Column(columnDefinition = "text") public String correctAnswer;
        public int points;
        @ElementCollection @CollectionTable(name = "question_option", joinColumns = @JoinColumn(name = "question_id"))
        @OrderColumn(name = "position") @Column(name = "option_text", length = 500)
        public List<String> options = new ArrayList<>();
    }

    @Entity(name = "AttemptRow")
    @Table(name = "attempt")
    public static class AttemptRow {
        @Id public UUID id;
        public UUID studentId;
        public UUID assignmentId;
        @ManyToOne @JoinColumn(name = "revision_id") public Revision revision;
        public Instant startedAt;
        public Instant completedAt;
        public Integer score;
        @ElementCollection @CollectionTable(name = "attempt_answer", joinColumns = @JoinColumn(name = "attempt_id"))
        @MapKeyColumn(name = "question_key") @Column(name = "answer", length = 4000)
        public Map<UUID, String> answers = new HashMap<>();
    }

    @Entity(name = "LabRow")
    @Table(name = "lab_record")
    public static class Lab {
        @Id public UUID attemptId;
        public String slotId;
        @Enumerated(EnumType.STRING) public LabSession.Status labStatus;
        @Enumerated(EnumType.STRING) public LabSession.StudentStatus studentStatus;
        @Enumerated(EnumType.STRING) public LabSession.TargetStatus targetStatus;
        @Enumerated(EnumType.STRING) public LabSession.Operation pendingOperation;
        public UUID commandId;
    }
}

