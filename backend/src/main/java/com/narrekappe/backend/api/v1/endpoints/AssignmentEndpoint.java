package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import static com.narrekappe.backend.api.v1.endpoints.SessionEndpoint.COOKIE;

@RestController
@RequestMapping("/api/v1")
public class AssignmentEndpoint {
    private final ActorContextProvider actors;
    private final CatalogService catalog;
    private final PlatformMapper mapper;

    public AssignmentEndpoint(ActorContextProvider actors, CatalogService catalog, PlatformMapper mapper) {
        this.actors = actors;
        this.catalog = catalog;
        this.mapper = mapper;
    }

    @GetMapping("/assignments")
    List<AssignmentSummary> studentCatalog(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return catalog.list(actors.current(cookie), false).stream().map(mapper::summary).toList();
    }

    @GetMapping("/admin/assignments")
    List<ManagementAssignment> management(@CookieValue(name = COOKIE, required = false) UUID cookie) {
        return catalog.list(actors.current(cookie), true).stream().map(mapper::management).toList();
    }

    @PostMapping("/admin/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    ManagementAssignment create(@CookieValue(name = COOKIE, required = false) UUID cookie,
                                @Valid @RequestBody AssignmentInput input) {
        return mapper.management(catalog.create(actors.current(cookie), mapper.assignmentEdit(input)));
    }

    @PutMapping("/admin/assignments/{id}")
    ManagementAssignment revise(@CookieValue(name = COOKIE, required = false) UUID cookie,
                                @PathVariable UUID id, @RequestParam UUID revision,
                                @Valid @RequestBody AssignmentInput input) {
        return mapper.management(catalog.revise(actors.current(cookie), id, revision, mapper.assignmentEdit(input)));
    }

    @DeleteMapping("/admin/assignments/{id}")
    ManagementAssignment archive(@CookieValue(name = COOKIE, required = false) UUID cookie,
                                 @PathVariable UUID id, @RequestParam UUID revision) {
        return mapper.management(catalog.archive(actors.current(cookie), id, revision));
    }
}

