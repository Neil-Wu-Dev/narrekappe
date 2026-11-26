package com.narrekappe.backend.services;

import com.narrekappe.backend.integrations.orchestrator.OrchestratorGateway;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.services.interfaces.InfrastructureService;
import java.util.List;

public final class Infrastructure implements InfrastructureService {
    private final OrchestratorGateway gateway;

    public Infrastructure(OrchestratorGateway gateway) {
        this.gateway = gateway;
    }

    @Override public TrainingEnvironment monitoring(GuestSession actor) {
        actor.requireMode(GuestSession.Mode.ADMIN);
        return gateway.monitoring();
    }

    @Override public List<InfrastructureAlert> alerts(GuestSession actor) {
        actor.requireMode(GuestSession.Mode.ADMIN);
        return gateway.alerts();
    }
}

