package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.*;
import java.util.UUID;

public interface LabStateStore {
    LabRecord read(Workspace.Context actor, UUID attemptId);
    LabRecord.Dispatch claim(Workspace.Context actor, UUID attemptId, LabSession.Operation operation);
    LabRecord observe(UUID workspaceId, LabRecord baseline, LabSession status);
    LabRecord confirmAbsent(UUID workspaceId, LabRecord baseline);
    LabRecord resolve(UUID workspaceId, LabSession.Command command, LabSession status, boolean rejected);
}
