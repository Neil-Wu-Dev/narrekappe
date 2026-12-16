package com.narrekappe.backend.exceptions;

public final class PlatformException extends RuntimeException {
    public enum Code {
        INVALID_INPUT, SESSION_REQUIRED, INVALID_CREDENTIALS, TOO_MANY_REQUESTS, MODE_REQUIRED, NOT_FOUND, CONFLICT,
        LAB_NOT_FOUND, ORCHESTRATOR_NOT_CONFIGURED, ORCHESTRATOR_UNREACHABLE,
        ORCHESTRATOR_CONNECTION_FAILED, ORCHESTRATOR_TIMEOUT, ORCHESTRATOR_REJECTED, ORCHESTRATOR_INVALID_RESPONSE
    }

    private final Code code;

    public PlatformException(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code code() {
        return code;
    }
}

