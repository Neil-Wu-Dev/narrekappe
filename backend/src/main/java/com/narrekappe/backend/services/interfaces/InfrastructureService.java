package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.*;
import java.util.List;

public interface InfrastructureService {
    List<LabSession> monitoring(Workspace.Context actor);
    List<InfrastructureAlert> alerts(Workspace.Context actor);
}
