package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.INVALID_INPUT;

public record Progress(UUID studentId, List<Assignment> publishedAssignments, List<Attempt> attempts) {
    public Progress {
        if (studentId == null || publishedAssignments == null || attempts == null
                || publishedAssignments.stream().anyMatch(id -> id == null)) {
            throw new PlatformException(INVALID_INPUT, "Progress requires a student, published catalog and attempt history.");
        }
        var practiced = new HashSet<UUID>();
        for (Attempt attempt : attempts) {
            if (attempt == null || !studentId.equals(attempt.studentId()) || !practiced.add(attempt.assignment().id())) {
                throw new PlatformException(INVALID_INPUT, "Progress requires one attempt per assignment for the same student.");
            }
        }
        attempts = List.copyOf(attempts);
        publishedAssignments = List.copyOf(publishedAssignments);
    }

    public long total() {
        var available = new HashSet<UUID>();
        publishedAssignments.forEach(assignment -> available.add(assignment.id()));
        attempts.forEach(attempt -> available.add(attempt.assignment().id()));
        return available.size();
    }

    public long completed() {
        return attempts.stream().filter(Attempt::completed).count();
    }

    public long inProgress() {
        return attempts.size() - completed();
    }

    public long earnedPoints() {
        return attempts.stream().filter(attempt -> attempt.score() != null).mapToLong(Attempt::score).sum();
    }

    public long possiblePoints() {
        return attempts.stream().filter(attempt -> attempt.score() != null).mapToLong(Attempt::maximumScore).sum();
    }
}

