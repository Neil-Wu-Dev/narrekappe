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

    @Override
    public LabRecord status(GuestSession actor, UUID id) {
        var baseline = state.read(actor, id);
        try {
            return state.observe(id, baseline, gateway.status(id));
        } catch (PlatformException error) {
            if (error.code() != LAB_NOT_FOUND || baseline.session() != null) throw error;
            return baseline;
        }
    }

    @Override
    public LabRecord command(GuestSession actor, UUID id, LabSession.Operation operation) {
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
            }) state.resolve(dispatch.command(), null, true);
            throw error;
        }
        return state.resolve(dispatch.command(), accepted, false);
    }
}

