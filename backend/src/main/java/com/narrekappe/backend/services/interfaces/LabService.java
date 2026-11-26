package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.GuestSession;
import com.narrekappe.backend.models.LabRecord;
import com.narrekappe.backend.models.LabSession;
import java.util.UUID;

public interface LabService {
    LabRecord status(GuestSession actor, UUID attemptId);
    LabRecord command(GuestSession actor, UUID attemptId, LabSession.Operation operation);
}

