package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.models.LabSession.Operation;
import com.narrekappe.backend.schemas.PlatformSchemas.LabView;
import com.narrekappe.backend.services.interfaces.*;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import static com.narrekappe.backend.api.v1.endpoints.SessionEndpoint.COOKIE;

@RestController
@RequestMapping("/api/v1/attempts/{id}/lab")
public class LabEndpoint {
    private final ActorContextProvider actors;
    private final LabService labs;
    private final PlatformMapper mapper;

    public LabEndpoint(ActorContextProvider actors, LabService labs, PlatformMapper mapper) {
        this.actors = actors;
        this.labs = labs;
        this.mapper = mapper;
    }

    @GetMapping
    LabView status(@CookieValue(name = COOKIE, required = false) UUID cookie, @PathVariable UUID id) {
        return mapper.lab(labs.status(actors.current(cookie), id));
    }

    @PostMapping("/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LabView start(@CookieValue(name = COOKIE, required = false) UUID cookie, @PathVariable UUID id) {
        return command(cookie, id, Operation.START);
    }

    @PostMapping("/stop")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LabView stop(@CookieValue(name = COOKIE, required = false) UUID cookie, @PathVariable UUID id) {
        return command(cookie, id, Operation.STOP);
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LabView reset(@CookieValue(name = COOKIE, required = false) UUID cookie, @PathVariable UUID id) {
        return command(cookie, id, Operation.RESET);
    }

    private LabView command(UUID cookie, UUID id, Operation operation) {
        return mapper.lab(labs.command(actors.current(cookie), id, operation));
    }
}

