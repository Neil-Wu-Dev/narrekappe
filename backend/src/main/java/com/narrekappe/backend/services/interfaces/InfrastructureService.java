package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.*;
import java.util.List;

public interface InfrastructureService {
    TrainingEnvironment monitoring(GuestSession actor);
    List<InfrastructureAlert> alerts(GuestSession actor);
}

