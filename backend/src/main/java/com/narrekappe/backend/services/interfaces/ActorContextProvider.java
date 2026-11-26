package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.GuestSession;
import java.util.UUID;

public interface ActorContextProvider {
    GuestSession select(UUID sessionId, GuestSession.Mode mode);
    GuestSession current(UUID sessionId);
}

