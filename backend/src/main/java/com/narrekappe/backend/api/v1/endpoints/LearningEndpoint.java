package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import static com.narrekappe.backend.api.v1.endpoints.SessionEndpoint.COOKIE;

@RestController
@RequestMapping("/api/v1")
public class LearningEndpoint {
    private final ActorContextProvider actors;
    private final LearningService learning;
    private final PlatformMapper mapper;

    public LearningEndpoint(ActorContextProvider actors, LearningService learning, PlatformMapper mapper) {
        this.actors = actors;
        this.learning = learning;
        this.mapper = mapper;
    }

    @PostMapping("/attempts")
    AttemptView start(@CookieValue(name = COOKIE, required = false) UUID cookie,
                      @Valid @RequestBody StartAttempt request) {
        return mapper.attempt(learning.start(actors.current(cookie), request.assignmentId()));
    }

    @GetMapping("/attempts/{id}")
    AttemptView attempt(@CookieValue(name = COOKIE, required = false) UUID cookie, @PathVariable UUID id) {
        return mapper.attempt(learning.get(actors.current(cookie), id));
    }

    @PutMapping("/attempts/{id}/submission")
    AttemptView submit(@CookieValue(name = COOKIE, required = false) UUID cookie, @PathVariable UUID id,
                       @Valid @RequestBody SubmitAttempt input) {
        return mapper.attempt(learning.submit(actors.current(cookie), id, mapper.submission(input)));
    }

    @GetMapping("/progress")
    ProgressView progress(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return mapper.progress(learning.progress(actors.current(cookie)));
    }

    @GetMapping("/admin/progress")
    List<ProgressView> group(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return learning.groupProgress(actors.current(cookie)).stream().map(mapper::progress).toList();
    }
}

