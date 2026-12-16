package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.*;
import java.util.List;
import java.util.UUID;

public interface LearningService {
    Attempt start(Workspace.Context actor, UUID assignmentId);
    Attempt get(Workspace.Context actor, UUID attemptId);
    Attempt review(Workspace.Context actor, UUID attemptId);
    Attempt submit(Workspace.Context actor, UUID attemptId, Attempt.Submission submission);
    Progress progress(Workspace.Context actor);
    List<Workspace.Student> groupProgress(Workspace.Context actor);
}
