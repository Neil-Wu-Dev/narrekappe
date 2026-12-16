package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class LearningEndpoint {
    private final LearningService learning;
    private final PlatformMapper mapper;

    public LearningEndpoint(LearningService learning, PlatformMapper mapper) {
        this.learning = learning;
        this.mapper = mapper;
    }

    @PostMapping("/attempts")
    AttemptView start(Workspace.Context actor,
                      @Valid @RequestBody StartAttempt request) {
        return mapper.attempt(learning.start(actor, request.assignmentId()));
    }

    @GetMapping("/attempts/{id}")
    AttemptView attempt(Workspace.Context actor, @PathVariable UUID id) {
        return mapper.attempt(learning.get(actor, id));
    }

    @GetMapping("/admin/attempts/{id}")
    AttemptView review(Workspace.Context actor, @PathVariable UUID id) {
        return mapper.attempt(learning.review(actor, id));
    }

    @PutMapping("/attempts/{id}/submission")
    AttemptView submit(Workspace.Context actor, @PathVariable UUID id,
                       @Valid @RequestBody SubmitAttempt input) {
        return mapper.attempt(learning.submit(actor, id, mapper.submission(input)));
    }

    @GetMapping("/progress")
    ProgressView progress(Workspace.Context actor) {
        return mapper.progress(learning.progress(actor));
    }

    @GetMapping("/admin/progress")
    List<StudentProgress> group(Workspace.Context actor) {
        return learning.groupProgress(actor).stream().map(mapper::studentProgress).toList();
    }
}

