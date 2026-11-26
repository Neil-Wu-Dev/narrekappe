package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import static com.narrekappe.backend.api.v1.endpoints.SessionEndpoint.COOKIE;

@RestController
@RequestMapping("/api/v1/admin")
public class InfrastructureEndpoint {
    private final ActorContextProvider actors;
    private final InfrastructureService infrastructure;
    private final PlatformMapper mapper;

    public InfrastructureEndpoint(ActorContextProvider actors, InfrastructureService infrastructure, PlatformMapper mapper) {
        this.actors = actors;
        this.infrastructure = infrastructure;
        this.mapper = mapper;
    }

    @GetMapping("/monitoring")
    Monitoring monitoring(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return mapper.monitoring(infrastructure.monitoring(actors.current(cookie)));
    }

    @GetMapping("/alerts")
    Alerts alerts(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return mapper.alerts(infrastructure.alerts(actors.current(cookie)));
    }
}

