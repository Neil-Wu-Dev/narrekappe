package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.Locale;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record Account(UUID id, String name, String email, Role role) {
    public enum Role { ADMIN, STUDENT }

    public static Account register(String name, String email, Role role, String password) {
        validatePassword(password);
        return new Account(UUID.randomUUID(), validName(name), emailKey(email), role);
    }

    public static String emailKey(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public Account rename(String name) {
        return new Account(id, validName(name), email, role);
    }

    public void requireRole(Role required) {
        if (role != required) throw new PlatformException(MODE_REQUIRED, "This account cannot perform that operation.");
    }

    static String validName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > 100) {
            throw new PlatformException(INVALID_INPUT, "Enter a name between 1 and 100 characters.");
        }
        return name.strip();
    }

    private static void validatePassword(String password) {
        if (password == null || password.codePointCount(0, password.length()) < 12 || password.length() > 256
                || password.codePoints().noneMatch(Character::isUpperCase)
                || password.codePoints().noneMatch(Character::isLowerCase)
                || password.codePoints().noneMatch(Character::isDigit)
                || password.codePoints().noneMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))) {
            throw new PlatformException(INVALID_INPUT, "Use at least 12 characters with uppercase, lowercase, a digit and a symbol.");
        }
    }
}
