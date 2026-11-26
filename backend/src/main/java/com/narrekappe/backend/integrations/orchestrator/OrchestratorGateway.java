package com.narrekappe.backend.integrations.orchestrator;

import com.narrekappe.backend.models.*;
import java.util.List;
import java.util.UUID;

public interface OrchestratorGateway {
    LabSession start(LabSession.Launch launch);
    LabSession status(UUID attemptId);
    LabSession stop(UUID attemptId);
    LabSession reset(UUID attemptId);
    TrainingEnvironment monitoring();
    List<InfrastructureAlert> alerts();
}

