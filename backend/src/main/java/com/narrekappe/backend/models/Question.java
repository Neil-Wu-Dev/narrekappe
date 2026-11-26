package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.List;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.INVALID_INPUT;

public record Question(UUID id, String prompt, Type type, List<String> options,
                       String correctAnswer, int points) {
    public enum Type { MULTIPLE_CHOICE, SHORT_ANSWER }

    public record Edit(UUID id, String prompt, Type type, List<String> options, String correctAnswer, int points) {
        public Edit {
            options = normalizeOptions(options);
        }
    }

    public Question {
        if (id == null || prompt == null || type == null || correctAnswer == null) {
            throw new PlatformException(INVALID_INPUT, "Provide all required question details.");
        }
        prompt = prompt.strip();
        correctAnswer = correctAnswer.strip();
        options = normalizeOptions(options);
        if (prompt.isEmpty() || correctAnswer.isEmpty() || points < 1 || points > 1000) {
            throw new PlatformException(INVALID_INPUT, "Each question needs a prompt, an answer and 1–1000 points.");
        }
        if (type == Type.MULTIPLE_CHOICE && (options.size() < 2 || options.size() > 20
                || options.stream().anyMatch(String::isEmpty) || options.stream().distinct().count() != options.size()
                || !options.contains(correctAnswer))) {
            throw new PlatformException(INVALID_INPUT, "Provide 2–20 distinct options and select one as the correct answer.");
        }
        if (type == Type.SHORT_ANSWER && !options.isEmpty()) {
            throw new PlatformException(INVALID_INPUT, "Short-answer questions cannot contain options.");
        }
    }

    static Question create(Edit change) {
        return fromEdit(change.id() == null ? UUID.randomUUID() : change.id(), change);
    }

    Question revise(Edit change) {
        if (!id.equals(change.id())) {
            throw new PlatformException(INVALID_INPUT, "A question edit must preserve its identity.");
        }
        return fromEdit(id, change);
    }

    public boolean accepts(String answer) {
        return answer != null && !answer.isBlank()
                && (type == Type.SHORT_ANSWER || options.contains(answer));
    }

    public int grade(String answer) {
        return accepts(answer) && correctAnswer.equals(answer.strip()) ? points : 0;
    }

    private static Question fromEdit(UUID id, Edit change) {
        return new Question(id, change.prompt(), change.type(), change.options(), change.correctAnswer(), change.points());
    }

    private static List<String> normalizeOptions(List<String> options) {
        if (options == null || options.stream().anyMatch(option -> option == null)) {
            throw new PlatformException(INVALID_INPUT, "Provide a valid question option list.");
        }
        return options.stream().map(String::strip).toList();
    }
}

