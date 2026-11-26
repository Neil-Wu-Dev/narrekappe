package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.Assignment;
import com.narrekappe.backend.models.GuestSession;
import java.util.List;
import java.util.UUID;

public interface CatalogService {
    List<Assignment> list(GuestSession actor, boolean management);
    Assignment create(GuestSession actor, Assignment.Edit edit);
    Assignment revise(GuestSession actor, UUID id, UUID expectedRevision, Assignment.Edit edit);
    Assignment archive(GuestSession actor, UUID id, UUID expectedRevision);
}

