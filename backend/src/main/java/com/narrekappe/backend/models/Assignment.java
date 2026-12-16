package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record Assignment(UUID id, UUID revisionId, String title, String description, String material,
                         String topic, Difficulty difficulty, Type type, int estimatedMinutes,
                         String templateId, boolean published, List<Question> questions) {
    public enum Difficulty { EASY, MEDIUM, HARD }
    public enum Type { THEORY, PRACTICAL }

    public record Edit(String title, String description, String material, String topic, Difficulty difficulty,
                       Type type, int estimatedMinutes, String templateId, boolean published,
                       List<Question.Edit> questions) {
        public Edit {
            if (questions == null || questions.stream().anyMatch(edit -> edit == null)) {
                throw new PlatformException(INVALID_INPUT, "Provide a valid question list.");
            }
            questions = List.copyOf(questions);
        }
    }

    public Assignment {
        if (id == null || revisionId == null || difficulty == null || type == null || material == null
                || title == null || description == null || topic == null || questions == null
                || questions.stream().anyMatch(question -> question == null)) {
            throw new PlatformException(INVALID_INPUT, "Provide all required assignment details.");
        }
        title = title.strip();
        description = description.strip();
        material = material.strip();
        topic = topic.strip();
        templateId = templateId == null || templateId.isBlank() ? null : templateId.strip();
        questions = List.copyOf(questions);
        if (title.isEmpty() || description.isEmpty() || topic.isEmpty() || estimatedMinutes < 6
                || estimatedMinutes > 1440) {
            throw new PlatformException(INVALID_INPUT, "Provide a title, mission, topic and duration of 6–1440 minutes.");
        }
        if (questions.size() > 100 || questions.stream().map(Question::id).distinct().count() != questions.size()) {
            throw new PlatformException(INVALID_INPUT, "An assignment can have at most 100 distinct questions.");
        }
        if (type == Type.THEORY && (templateId != null || published && questions.isEmpty())) {
            throw new PlatformException(INVALID_INPUT, "Theory assignments require questions before publication and cannot have a VM template.");
        }
        if (type == Type.PRACTICAL && (!questions.isEmpty() || published && templateId == null)) {
            throw new PlatformException(INVALID_INPUT, "Practical assignments require a template before publication and cannot contain theory questions.");
        }
    }

    public static Assignment create(Edit edit) {
        return revision(UUID.randomUUID(), edit, Map.of());
    }

    public Assignment revise(UUID expectedRevision, Edit edit) {
        requireRevision(expectedRevision);
        Map<UUID, Question> existing = new HashMap<>();
        questions.forEach(question -> existing.put(question.id(), question));
        return revision(id, edit, existing);
    }

    public Assignment archive(UUID expectedRevision) {
        requireRevision(expectedRevision);
        if (!published) return this;
        return new Assignment(id, UUID.randomUUID(), title, description, material, topic, difficulty,
                type, estimatedMinutes, templateId, false, questions);
    }

    public boolean requiresLab() {
        return type == Type.PRACTICAL;
    }

    public Assignment withTopic(Topic currentTopic) {
        return topic.equals(currentTopic.name()) ? this : new Assignment(id, revisionId, title, description,
                material, currentTopic.name(), difficulty, type, estimatedMinutes, templateId, published, questions);
    }

    public int maximumScore() {
        return questions.stream().mapToInt(Question::points).sum();
    }

    public int grade(Map<UUID, String> answers) {
        if (requiresLab() || answers == null || answers.size() != questions.size()
                || questions.stream().anyMatch(question -> !question.accepts(answers.get(question.id())))) {
            throw new PlatformException(INVALID_INPUT, "Submit a valid answer for every question.");
        }
        return questions.stream().mapToInt(question -> question.grade(answers.get(question.id()))).sum();
    }

    private static Assignment revision(UUID id, Edit edit, Map<UUID, Question> existing) {
        if (edit == null) throw new PlatformException(INVALID_INPUT, "Provide assignment details.");
        // Reconcile the ordered question collection as one change, so replacement and publication are atomic.
        List<Question> revised = edit.questions().stream().map(change -> {
            Question question = change.id() == null ? null : existing.get(change.id());
            return question == null ? Question.create(change) : question.revise(change);
        }).toList();
        return new Assignment(id, UUID.randomUUID(), edit.title(), edit.description(), edit.material(),
                edit.topic(), edit.difficulty(), edit.type(), edit.estimatedMinutes(), edit.templateId(),
                edit.published(), revised);
    }

    public void requireRevision(UUID expectedRevision) {
        if (!revisionId.equals(expectedRevision)) {
            throw new PlatformException(CONFLICT, "This assignment changed. Reload it before saving.");
        }
    }
}

