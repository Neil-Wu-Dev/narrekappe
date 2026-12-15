package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import static com.narrekappe.backend.api.v1.endpoints.SessionEndpoint.COOKIE;

@RestController
@RequestMapping("/api/v1")
public class WorkspaceEndpoint {
    private final ActorContextProvider accounts;
    private final WorkspaceService workspaces;
    private final PlatformMapper mapper;

    public WorkspaceEndpoint(ActorContextProvider accounts, WorkspaceService workspaces, PlatformMapper mapper) {
        this.accounts = accounts;
        this.workspaces = workspaces;
        this.mapper = mapper;
    }

    @GetMapping("/workspaces")
    List<Space> list(@CookieValue(name = COOKIE, required = false) String token) {
        return workspaces.list(accounts.current(token)).stream().map(mapper::workspace).toList();
    }

    @PatchMapping("/admin/workspace")
    Space rename(Workspace.Context actor, @Valid @RequestBody Name name) {
        return mapper.workspace(workspaces.rename(actor, name.name()));
    }

    @PostMapping("/admin/students")
    Profile add(Workspace.Context actor, @Valid @RequestBody StudentEmail request) {
        return mapper.profile(workspaces.add(actor, request.email()));
    }

    @DeleteMapping("/admin/students/{id}")
    RemovedStudent remove(Workspace.Context actor, @PathVariable UUID id) {
        return new RemovedStudent(workspaces.remove(actor, id).cleanupPending());
    }

    @GetMapping("/admin/students/cleanup")
    CleanupStatus cleanup(Workspace.Context actor) {
        return new CleanupStatus(workspaces.pending(actor));
    }
}
