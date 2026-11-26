package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.*;
import java.util.UUID;

public interface LabStateStore {
    LabRecord read(GuestSession actor, UUID attemptId);
    LabRecord.Dispatch claim(GuestSession actor, UUID attemptId, LabSession.Operation operation);
    LabRecord observe(UUID attemptId, LabRecord baseline, LabSession status);
    LabRecord resolve(LabSession.Command command, LabSession status, boolean rejected);
}

