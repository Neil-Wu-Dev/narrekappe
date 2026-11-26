package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.*;
import com.narrekappe.backend.services.interfaces.LabStateStore;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import static com.narrekappe.backend.exceptions.PlatformException.Code.NOT_FOUND;

public class PersistedLabState implements LabStateStore {
    private final AttemptRepository attempts;
    private final LabRepository labs;

    public PersistedLabState(AttemptRepository attempts, LabRepository labs) {
        this.attempts = attempts;
        this.labs = labs;
    }

    @Override @Transactional(readOnly = true)
    public LabRecord read(GuestSession actor, UUID id) {
        requireVisible(actor, id, false);
        return labs.lab(id);
    }

    @Override @Transactional
    public LabRecord.Dispatch claim(GuestSession actor, UUID id, LabSession.Operation operation) {
        var attempt = requireVisible(actor, id, true);
        var claimed = labs.lab(id).claim(operation);
        var dispatch = claimed.dispatch(attempt, actor);
        labs.save(claimed);
        return dispatch;
    }

    @Override @Transactional
    public LabRecord observe(UUID id, LabRecord baseline, LabSession status) {
        lockAttempt(id);
        var current = labs.lab(id);
        if (!current.equals(baseline)) return current;
        var next = current.observe(status);
        if (!next.equals(current)) labs.save(next);
        return next;
    }

    @Override @Transactional
    public LabRecord resolve(LabSession.Command command, LabSession status, boolean rejected) {
        lockAttempt(command.attemptId());
        var current = labs.lab(command.attemptId());
        var next = rejected ? current.reject(command) : current.accept(command, status);
        if (next != current) labs.save(next);
        return next;
    }

    private Attempt requireVisible(GuestSession actor, UUID id, boolean lock) {
        return attempts.attempt(id, lock).filter(attempt -> attempt.labVisibleTo(actor))
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Practical attempt was not found."));
    }

    private void lockAttempt(UUID id) {
        if (attempts.attempt(id, true).isEmpty()) {
            throw new PlatformException(NOT_FOUND, "Attempt was not found.");
        }
    }
}

