package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.models.LabSession.Operation;
import com.narrekappe.backend.schemas.PlatformSchemas.LabView;
import com.narrekappe.backend.services.interfaces.*;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/attempts/{id}/lab")
public class LabEndpoint {
    private final LabService labs;
    private final PlatformMapper mapper;

    public LabEndpoint(LabService labs, PlatformMapper mapper) {
        this.labs = labs;
        this.mapper = mapper;
    }

    @GetMapping
    LabView status(Workspace.Context actor, @PathVariable UUID id) {
        return mapper.lab(labs.status(actor, id), actor.account().role());
    }

    @PostMapping("/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LabView start(Workspace.Context actor, @PathVariable UUID id) {
        return command(actor, id, Operation.START);
    }

    @PostMapping("/stop")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LabView stop(Workspace.Context actor, @PathVariable UUID id) {
        return command(actor, id, Operation.STOP);
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LabView reset(Workspace.Context actor, @PathVariable UUID id) {
        return command(actor, id, Operation.RESET);
    }

    private LabView command(Workspace.Context actor, UUID id, Operation operation) {
        return mapper.lab(labs.command(actor, id, operation), actor.account().role());
    }
}

