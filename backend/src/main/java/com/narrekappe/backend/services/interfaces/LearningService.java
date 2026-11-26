package com.narrekappe.backend.services.interfaces;

import com.narrekappe.backend.models.*;
import java.util.List;
import java.util.UUID;

public interface LearningService {
    Attempt start(GuestSession actor, UUID assignmentId);
    Attempt get(GuestSession actor, UUID attemptId);
    Attempt submit(GuestSession actor, UUID attemptId, Attempt.Submission submission);
    Progress progress(GuestSession actor);
    List<Progress> groupProgress(GuestSession actor);
}

