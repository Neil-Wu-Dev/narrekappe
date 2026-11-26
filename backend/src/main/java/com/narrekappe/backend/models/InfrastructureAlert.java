package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.stream.Stream;
import static com.narrekappe.backend.exceptions.PlatformException.Code.ORCHESTRATOR_INVALID_RESPONSE;

public record InfrastructureAlert(String alertId, String attemptId, String slotId,
                                  String source, String type, String message) {
    public InfrastructureAlert {
        if (Stream.of(alertId, source, type, message).anyMatch(value -> value == null || value.isBlank())) {
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "An infrastructure alert requires an ID, source, type and message.");
        }
    }

    public boolean belongsToLab(String id) {
        return id != null && id.equals(attemptId);
    }
}

