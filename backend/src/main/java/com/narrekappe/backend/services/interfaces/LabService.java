package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.models.LabRecord;
import com.narrekappe.backend.models.LabSession;
import java.util.UUID;

public interface LabService {
    LabRecord status(Workspace.Context actor, UUID attemptId);
    LabRecord command(Workspace.Context actor, UUID attemptId, LabSession.Operation operation);
    void stopRemovedStudentLab(Workspace.Context owner, UUID attemptId);
}
