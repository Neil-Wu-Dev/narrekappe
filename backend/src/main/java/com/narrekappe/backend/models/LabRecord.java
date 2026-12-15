package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.net.URI;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record LabRecord(UUID attemptId, LabSession session, LabSession.Operation pending, UUID commandId) {
    public LabRecord {
        if (attemptId == null || (pending == null) != (commandId == null)) {
            throw new PlatformException(INVALID_INPUT, "A lab record needs an attempt and a matching operation and command ID.");
        }
        if (session != null) session.requireSameAttempt(attemptId.toString());
    }

    public boolean canStart() {
        return pending == null && (session == null || session.stopped());
    }

    public boolean canStop() {
        return pending == null && session != null && session.canStop();
    }

    public boolean canReset() {
        return pending == null && session != null && session.canReset();
    }

    public URI connectUrl() {
        return pending == null && session != null && session.canConnect() ? session.connectUrl() : null;
    }

    public boolean confirmsStopped() {
        return pending == null && session != null && session.stopped();
    }

    public LabRecord claim(LabSession.Operation operation) {
        if (operation == null) throw new PlatformException(INVALID_INPUT, "Select a lab operation.");
        if (pending != null) {
            throw new PlatformException(CONFLICT, "A lab request is awaiting confirmation. Refresh the lab status.");
        }
        boolean allowed = switch (operation) {
            case START -> canStart();
            case STOP -> canStop();
            case RESET -> canReset();
        };
        if (!allowed) throw new PlatformException(CONFLICT, "This lab action is unavailable in the current state.");
        return new LabRecord(attemptId, session, operation, UUID.randomUUID());
    }

    public Dispatch dispatch(Attempt attempt, Workspace.Context actor) {
        if (pending == null || !attemptId.equals(attempt.id()) || !attempt.labVisibleTo(actor)) {
            throw new PlatformException(CONFLICT, "This lab action is unavailable in the current state.");
        }
        if (pending == LabSession.Operation.START) actor.requireRole(Account.Role.STUDENT);
        return new Dispatch(new LabSession.Command(attemptId, commandId, pending),
                pending == LabSession.Operation.START ? attempt.launch() : null);
    }

    public LabRecord accept(LabSession.Command command, LabSession actual) {
        return handles(command) ? resolve(actual) : this;
    }

    public LabRecord reject(LabSession.Command command) {
        return handles(command) ? new LabRecord(attemptId, session, null, null) : this;
    }

    public LabRecord observe(LabSession actual) {
        if (actual == null) throw missingStatus();
        actual.requireSameAttempt(attemptId.toString());
        return pending == null || actual.confirms(pending) ? resolve(actual) : this;
    }

    public LabRecord confirmAbsent() {
        if (pending == LabSession.Operation.START) return this;
        return new LabRecord(attemptId, null, null, null);
    }

    private boolean handles(LabSession.Command command) {
        return pending == command.operation() && attemptId.equals(command.attemptId()) && command.requestId().equals(commandId);
    }

    private LabRecord resolve(LabSession actual) {
        if (actual == null) throw missingStatus();
        return new LabRecord(attemptId, session == null ? actual : session.update(actual), null, null);
    }

    private static PlatformException missingStatus() {
        return new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator omitted the lab status.");
    }

    public record Dispatch(LabSession.Command command, LabSession.Launch launch) {
        public Dispatch {
            if (command == null || (command.operation() == LabSession.Operation.START) != (launch != null)
                    || launch != null && !command.attemptId().equals(launch.attemptId())) {
                throw new PlatformException(INVALID_INPUT, "A start command requires launch details for the same attempt.");
            }
        }
    }
}

