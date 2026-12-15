package com.narrekappe.backend.services;

import com.narrekappe.backend.integrations.orchestrator.OrchestratorGateway;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.AttemptRepository;
import com.narrekappe.backend.services.interfaces.InfrastructureService;
import java.util.List;
import static com.narrekappe.backend.models.Account.Role.ADMIN;

public final class Infrastructure implements InfrastructureService {
    private final OrchestratorGateway gateway;
    private final WorkspaceAccess access;
    private final AttemptRepository attempts;

    public Infrastructure(OrchestratorGateway gateway, WorkspaceAccess access, AttemptRepository attempts) {
        this.gateway = gateway;
        this.access = access;
        this.attempts = attempts;
    }

    @Override public List<LabSession> monitoring(Workspace.Context actor) {
        var workspace = access.require(actor, ADMIN, false);
        var ids = attempts.labIdentifiers(workspace.id());
        return gateway.monitoring().labs().stream().filter(lab -> ids.contains(lab.attemptId())).toList();
    }

    @Override public List<InfrastructureAlert> alerts(Workspace.Context actor) {
        var workspace = access.require(actor, ADMIN, false);
        var ids = attempts.labIdentifiers(workspace.id());
        return gateway.alerts().stream().filter(alert -> alert.attemptId() != null && ids.contains(alert.attemptId())).toList();
    }
}
