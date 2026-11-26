package com.narrekappe.backend.repositories.interfaces;

import com.narrekappe.backend.models.LabRecord;
import java.util.UUID;

public interface LabRepository {
    LabRecord lab(UUID attemptId);
    void save(LabRecord record);
}

