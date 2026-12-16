package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.Locale;
import static com.narrekappe.backend.exceptions.PlatformException.Code.INVALID_INPUT;

public record Topic(String name) {
    public Topic {
        if (name == null || name.isBlank() || name.length() > 80) {
            throw new PlatformException(INVALID_INPUT, "Select a valid topic.");
        }
    }

    public static Topic create(String input) {
        if (input == null) throw invalidName();
        var normalized = input.strip().replaceAll(" +", " ");
        if (normalized.length() > 20 || !normalized.matches("[A-Za-z0-9]+(?:[ &-]+[A-Za-z0-9]+)*")
                || !normalized.matches(".*[A-Za-z].*")) throw invalidName();
        return new Topic(normalized.toUpperCase(Locale.ROOT));
    }

    private static PlatformException invalidName() {
        return new PlatformException(INVALID_INPUT, "Use 1–20 characters with letters, optional digits, spaces, & or hyphens.");
    }
}
