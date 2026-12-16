package com.narrekappe.backend.schemas;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.narrekappe.backend.models.Assignment;
import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Question;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PlatformSchemas {
    private PlatformSchemas() {}

    public record Register(@NotBlank @Size(max = 100) String name, @NotBlank @Email @Size(max = 254) String email,
                           @NotNull Account.Role role, @NotBlank @Size(max = 256) String password) {
        public Register { if (email != null) email = email.strip(); }
        @Override public String toString() { return "Register[redacted]"; }
    }
    public record Credentials(@NotBlank @Email @Size(max = 254) String email,
                              @NotBlank @Size(max = 256) String password) {
        public Credentials { if (email != null) email = email.strip(); }
        @Override public String toString() { return "Credentials[redacted]"; }
    }
    public record Name(@NotBlank @Size(max = 100) String name) {}
    public record TopicName(@NotBlank @Size(max = 80) String name) {}
    public record StudentSelection(@NotEmpty @Size(max = 100) Set<@NotNull UUID> studentIds) {}
    public record RemovedStudents(int removed, long cleanupPending) {}
    public record StudentEmail(@NotBlank @Email @Size(max = 254) String email) {
        public StudentEmail { if (email != null) email = email.strip(); }
    }
    public record Profile(UUID id, String name, String email, Account.Role role) {}
    public record Space(UUID id, String name, String ownerName) {}
    public record Message(String message) {}
    public record RemovedStudent(boolean cleanupPending) {}
    public record CleanupStatus(long pending) {}
    public record QuestionInput(UUID id, @NotBlank @Size(max = 4000) String prompt,
                                @NotNull Question.Type type,
                                @NotNull @Size(max = 20) List<@NotBlank @Size(max = 500) String> options,
                                @NotBlank @Size(max = 4000) String correctAnswer,
                                @Min(1) @Max(1000) int points) {}
    public record AssignmentInput(@NotBlank @Size(max = 160) String title,
                                  @NotBlank @Size(max = 8000) String description,
                                  @NotNull @Size(max = 32000) String material,
                                  @NotBlank @Size(max = 80) String topic,
                                  @NotNull Assignment.Difficulty difficulty, @NotNull Assignment.Type type,
                                  @Min(6) @Max(1440) int estimatedMinutes, @Size(max = 160) String templateId,
                                  boolean published, @NotNull @Size(max = 100) List<@NotNull @Valid QuestionInput> questions) {}
    public record AssignmentSummary(UUID id, String title, String description, String topic,
                                    Assignment.Difficulty difficulty, Assignment.Type type, int estimatedMinutes) {}
    public record StudentQuestion(UUID id, String prompt, Question.Type type, List<String> options, int points) {}
    public record StudentAssignment(AssignmentSummary summary, String material, List<StudentQuestion> questions) {}
    public record ManagementAssignment(UUID id, UUID revisionId, AssignmentInput content) {}
    public record StartAttempt(@NotNull UUID assignmentId) {}
    public record SubmitAttempt(@NotNull @Size(max = 100) Map<UUID, @NotNull @Size(max = 4000) String> answers,
                                boolean manualCompletion) {}
    public record AttemptSummary(UUID id, AssignmentSummary assignment, Instant startedAt, Instant completedAt,
                                 Integer score, Integer maxScore) {}
    public record QuestionResult(UUID questionId, String correctAnswer, boolean correct, int earnedPoints) {}
    public record AttemptView(AttemptSummary attempt, StudentAssignment assignment, Map<UUID, String> answers,
                              List<QuestionResult> results, long incorrectCount) {}
    public record ProgressView(UUID studentId, long total, long completed, long inProgress, List<AttemptSummary> attempts,
                               List<AssignmentSummary> catalog, long earnedPoints, long possiblePoints) {}
    public record StudentProgress(UUID studentId, String name, String email, long total, long completed,
                                  long inProgress, List<AttemptSummary> attempts, long earnedPoints, long possiblePoints) {}

    public record LabView(String slotId, String labStatus, String studentVmStatus, String targetVmStatus,
                          String connectUrl, String pendingOperation, boolean canStart, boolean canStop,
                          boolean canReset) {}
    public record Monitoring(List<MonitoredLab> labs) {}
    public record MonitoredLab(String attemptId, String slotId, String labStatus, StudentVm studentVM, TargetVm targetVM) {}
    public record StudentVm(String status, int cpu) {}
    public record TargetVm(String status) {}
    public record Alerts(List<Alert> alerts) {}
    public record Alert(String alertId, String attemptId, String slotId, String source, String type, String message) {}
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record Problem(String code, String message, Map<String, String> fields) {}
}

