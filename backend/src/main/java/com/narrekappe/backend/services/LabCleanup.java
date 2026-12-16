package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.services.interfaces.WorkspaceService;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

public final class LabCleanup {
    private final WorkspaceService workspaces;
    private final org.slf4j.Logger logger = LoggerFactory.getLogger(LabCleanup.class);

    public LabCleanup(WorkspaceService workspaces) { this.workspaces = workspaces; }

    @Scheduled(fixedDelay = 15_000)
    public void retry() {
        for (var membership : workspaces.pendingCleanup()) {
            try {
                workspaces.cleanRemovedLabs(membership);
            } catch (PlatformException failure) {
                logger.debug("Offboarded lab cleanup waiting: {}", failure.code());
            }
        }
    }
}
