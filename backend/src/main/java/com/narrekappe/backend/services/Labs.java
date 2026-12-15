package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.integrations.orchestrator.OrchestratorGateway;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.services.interfaces.*;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.LAB_NOT_FOUND;

public final class Labs implements LabService {
    private final LabStateStore state;
    private final OrchestratorGateway gateway;

    public Labs(LabStateStore state, OrchestratorGateway gateway) {
        this.state = state;
        this.gateway = gateway;
    }

    @Override public LabRecord status(Workspace.Context actor, UUID id) {
        var baseline = state.read(actor, id);
        try {
            var observed = state.observe(actor.workspaceId(), baseline, gateway.status(id));
            if (observed.connectUrl() != null && actor.account().role() == Account.Role.STUDENT) {
                state.read(actor, id);
            }
            return observed;
        } catch (PlatformException error) {
            if (error.code() != LAB_NOT_FOUND || baseline.session() != null) throw error;
            return baseline;
        }
    }

    @Override public LabRecord command(Workspace.Context actor, UUID id, LabSession.Operation operation) {
        var dispatch = state.claim(actor, id, operation);
        LabSession accepted;
        try {
            accepted = switch (operation) {
                case START -> gateway.start(dispatch.launch());
                case STOP -> gateway.stop(id);
                case RESET -> gateway.reset(id);
            };
        } catch (PlatformException error) {
            if (switch (error.code()) {
                case LAB_NOT_FOUND, ORCHESTRATOR_NOT_CONFIGURED, ORCHESTRATOR_CONNECTION_FAILED, ORCHESTRATOR_REJECTED, CONFLICT -> true;
                default -> false;
            }) state.resolve(actor.workspaceId(), dispatch.command(), null, true);
            throw error;
        }
        return state.resolve(actor.workspaceId(), dispatch.command(), accepted, false);
    }

    @Override public void stopRemovedStudentLab(Workspace.Context owner, UUID id) {
        owner.requireRole(Account.Role.ADMIN);
        var baseline = state.read(owner, id);
        LabRecord current;
        try {
            current = state.observe(owner.workspaceId(), baseline, gateway.status(id));
        } catch (PlatformException error) {
            if (error.code() != LAB_NOT_FOUND) throw error;
            state.confirmAbsent(owner.workspaceId(), baseline);
            return;
        }
        if (current.canStop()) command(owner, id, LabSession.Operation.STOP);
    }
}
