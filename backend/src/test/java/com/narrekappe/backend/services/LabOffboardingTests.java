package com.narrekappe.backend.services;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.integrations.orchestrator.OrchestratorGateway;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.services.interfaces.LabStateStore;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.narrekappe.backend.exceptions.PlatformException.Code.LAB_NOT_FOUND;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertSame;

class LabOffboardingTests {
    private final UUID id = UUID.randomUUID();
    private final Workspace.Context owner = new Workspace.Context(
            new Account(UUID.randomUUID(), "Owner", "owner@example.invalid", Account.Role.ADMIN), UUID.randomUUID());
    private final LabStateStore state = mock(LabStateStore.class);
    private final OrchestratorGateway gateway = mock(OrchestratorGateway.class);
    private final Labs labs = new Labs(state, gateway);

    @Test
    void stopsAConfirmedReadyLabThroughTheExistingOrchestratorContract() {
        var ready = new LabSession(id.toString(), "slot", LabSession.Status.READY,
                new LabSession.StudentVm(LabSession.StudentStatus.RUNNING, null),
                new LabSession.TargetVm(LabSession.TargetStatus.RUNNING), null);
        var record = new LabRecord(id, ready, null, null);
        var command = new LabSession.Command(id, UUID.randomUUID(), LabSession.Operation.STOP);
        var stopping = new LabSession(id.toString(), null, LabSession.Status.STOPPING, null, null, null);
        when(state.read(owner, id)).thenReturn(record);
        when(gateway.status(id)).thenReturn(ready);
        when(state.observe(owner.workspaceId(), record, ready)).thenReturn(record);
        when(state.claim(owner, id, LabSession.Operation.STOP)).thenReturn(new LabRecord.Dispatch(command, null));
        when(gateway.stop(id)).thenReturn(stopping);
        labs.stopRemovedStudentLab(owner, id);
        var ordered = inOrder(gateway);
        ordered.verify(gateway).status(id);
        ordered.verify(gateway).stop(id);
        verify(state).resolve(owner.workspaceId(), command, stopping, false);
    }

    @Test
    void absenceDoesNotReleaseAnUnconfirmedStartOrIssueADuplicateCommand() {
        var starting = new LabRecord(id, null, null, null).claim(LabSession.Operation.START);
        when(state.read(owner, id)).thenReturn(starting);
        when(gateway.status(id)).thenThrow(new PlatformException(LAB_NOT_FOUND, "No lab yet."));
        assertSame(starting, starting.confirmAbsent());
        labs.stopRemovedStudentLab(owner, id);
        verify(state).confirmAbsent(owner.workspaceId(), starting);
        verify(gateway, never()).stop(id);
    }
}
