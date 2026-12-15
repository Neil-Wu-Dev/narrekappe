package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.Assignment;
import com.narrekappe.backend.models.Workspace;
import java.util.List;
import java.util.UUID;

public interface CatalogService {
    List<Assignment> list(Workspace.Context actor, boolean management);
    Assignment create(Workspace.Context actor, Assignment.Edit edit);
    Assignment revise(Workspace.Context actor, UUID id, UUID expectedRevision, Assignment.Edit edit);
    Assignment archive(Workspace.Context actor, UUID id, UUID expectedRevision);
}

