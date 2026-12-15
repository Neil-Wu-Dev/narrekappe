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
    private final WorkspaceAccess access;

    public PersistedLabState(AttemptRepository attempts, LabRepository labs, WorkspaceAccess access) {
        this.attempts = attempts;
        this.labs = labs;
        this.access = access;
    }

    @Override @Transactional(readOnly = true)
    public LabRecord read(Workspace.Context actor, UUID id) {
        requireVisible(actor, id, false);
        return labs.lab(id);
    }

    @Override @Transactional
    public LabRecord.Dispatch claim(Workspace.Context actor, UUID id, LabSession.Operation operation) {
        var attempt = requireVisible(actor, id, true);
        var claimed = labs.lab(id).claim(operation);
        var dispatch = claimed.dispatch(attempt, actor);
        labs.save(claimed);
        return dispatch;
    }

    @Override @Transactional
    public LabRecord observe(UUID scope, LabRecord baseline, LabSession status) {
        var current = lockLab(scope, baseline.attemptId());
        if (!current.equals(baseline)) return current;
        var next = current.observe(status);
        if (!next.equals(current)) labs.save(next);
        return next;
    }

    @Override @Transactional
    public LabRecord confirmAbsent(UUID scope, LabRecord baseline) {
        var current = lockLab(scope, baseline.attemptId());
        if (!current.equals(baseline)) return current;
        var next = current.confirmAbsent();
        if (!next.equals(current)) labs.save(next);
        return next;
    }

    @Override @Transactional
    public LabRecord resolve(UUID scope, LabSession.Command command, LabSession status, boolean rejected) {
        var current = lockLab(scope, command.attemptId());
        var next = rejected ? current.reject(command) : current.accept(command, status);
        if (next != current) labs.save(next);
        return next;
    }

    private Attempt requireVisible(Workspace.Context actor, UUID id, boolean lock) {
        var scope = access.require(actor, actor.account().role(), lock).id();
        return attempts.attempt(scope, id, lock).filter(attempt -> attempt.labVisibleTo(actor))
                .orElseThrow(() -> new PlatformException(NOT_FOUND, "Practical attempt was not found."));
    }

    private LabRecord lockLab(UUID scope, UUID id) {
        if (attempts.attempt(scope, id, true).isEmpty()) {
            throw new PlatformException(NOT_FOUND, "Attempt was not found.");
        }
        return labs.lab(id);
    }
}
