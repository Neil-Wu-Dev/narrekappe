package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
public class InfrastructureEndpoint {
    private final InfrastructureService infrastructure;
    private final PlatformMapper mapper;

    public InfrastructureEndpoint(InfrastructureService infrastructure, PlatformMapper mapper) {
        this.infrastructure = infrastructure;
        this.mapper = mapper;
    }

    @GetMapping("/monitoring")
    Monitoring monitoring(Workspace.Context actor) {
        return mapper.monitoring(infrastructure.monitoring(actor));
    }

    @GetMapping("/alerts")
    Alerts alerts(Workspace.Context actor) {
        return mapper.alerts(infrastructure.alerts(actor));
    }
}

