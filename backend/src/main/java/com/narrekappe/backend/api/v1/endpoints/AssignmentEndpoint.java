package com.narrekappe.backend.api.v1.endpoints;

import com.narrekappe.backend.mappers.PlatformMapper;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.models.Topic;
import com.narrekappe.backend.schemas.PlatformSchemas.*;
import com.narrekappe.backend.services.interfaces.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AssignmentEndpoint {
    private final CatalogService catalog;
    private final PlatformMapper mapper;

    public AssignmentEndpoint(CatalogService catalog, PlatformMapper mapper) {
        this.catalog = catalog;
        this.mapper = mapper;
    }

    @GetMapping("/assignments")
    List<AssignmentSummary> studentCatalog(Workspace.Context actor) {
        return catalog.list(actor, false).stream().map(mapper::summary).toList();
    }

    @GetMapping("/admin/assignments")
    List<ManagementAssignment> management(Workspace.Context actor) {
        return catalog.list(actor, true).stream().map(mapper::management).toList();
    }

    @GetMapping("/admin/assignments/published")
    List<AssignmentSummary> published(Workspace.Context actor) {
        return catalog.list(actor, true).stream().filter(assignment -> assignment.published()).map(mapper::summary).toList();
    }

    @PostMapping("/admin/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    ManagementAssignment create(Workspace.Context actor,
                                @Valid @RequestBody AssignmentInput input) {
        return mapper.management(catalog.create(actor, mapper.assignmentEdit(input)));
    }

    @PutMapping("/admin/assignments/{id}")
    ManagementAssignment revise(Workspace.Context actor,
                                @PathVariable UUID id, @RequestParam UUID revision,
                                @Valid @RequestBody AssignmentInput input) {
        return mapper.management(catalog.revise(actor, id, revision, mapper.assignmentEdit(input)));
    }

    @DeleteMapping("/admin/assignments/{id}")
    ManagementAssignment archive(Workspace.Context actor,
                                 @PathVariable UUID id, @RequestParam UUID revision) {
        return mapper.management(catalog.archive(actor, id, revision));
    }

    @DeleteMapping("/admin/assignments/{id}/catalog-entry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Workspace.Context actor, @PathVariable UUID id, @RequestParam UUID revision) {
        catalog.delete(actor, id, revision);
    }

    @GetMapping("/admin/topics")
    List<TopicName> topics(Workspace.Context actor) {
        return catalog.topics(actor).stream().map(mapper::topic).toList();
    }

    @PostMapping("/admin/topics")
    @ResponseStatus(HttpStatus.CREATED)
    TopicName createTopic(Workspace.Context actor, @Valid @RequestBody TopicName input) {
        return mapper.topic(catalog.addTopic(actor, mapper.newTopic(input)));
    }

    @DeleteMapping("/admin/topics")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteTopic(Workspace.Context actor, @RequestParam String name) {
        catalog.removeTopic(actor, new Topic(name));
    }
}

