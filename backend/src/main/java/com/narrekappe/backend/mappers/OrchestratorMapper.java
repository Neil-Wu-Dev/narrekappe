package com.narrekappe.backend.mappers;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.integrations.orchestrator.OrchestratorPayloads.*;
import com.narrekappe.backend.models.*;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import static com.narrekappe.backend.exceptions.PlatformException.Code.ORCHESTRATOR_INVALID_RESPONSE;

public final class OrchestratorMapper {
    public Start launch(LabSession.Launch launch) {
        return new Start(launch.attemptId().toString(), launch.studentId().toString(), launch.templateId());
    }

    public LabSession lab(String id, Lab data, boolean requireSlot, boolean requireStudent, boolean requireTarget) {
        var phase = status(LabSession.Status.class, data.labStatus());
        String slot = requireSlot ? required(data.slotId()) : data.slotId();
        var student = data.studentVM();
        var target = data.targetVM();
        require(!requireStudent || student != null);
        require(!requireTarget || target != null);
        return new LabSession(id, slot, phase,
                student == null ? null : new LabSession.StudentVm(status(LabSession.StudentStatus.class, student.status()), student.cpu()),
                target == null ? null : new LabSession.TargetVm(status(LabSession.TargetStatus.class, target.status())),
                phase == LabSession.Status.READY && data.connectUrl() != null ? parseUri(data.connectUrl()) : null);
    }

    public TrainingEnvironment monitoring(Monitoring data) {
        var slots = data.slots();
        var server = data.server();
        require(slots != null && server != null && data.labs() != null);
        require(slots.total() != null && slots.used() != null && slots.free() != null
                && server.cpu() != null && server.ram() != null && server.storage() != null);
        return new TrainingEnvironment(new TrainingEnvironment.Slots(slots.total(), slots.used(), slots.free()),
                new TrainingEnvironment.Server(server.cpu(), server.ram(), server.storage()),
                data.labs().stream().map(item -> {
                    require(item != null);
                    return lab(item.attemptId(), item, false, false, false);
                }).toList());
    }

    public List<InfrastructureAlert> alerts(Alerts data) {
        require(data.alerts() != null);
        return data.alerts().stream().map(alert -> {
            require(alert != null);
            return new InfrastructureAlert(alert.alertId(), alert.attemptId(), alert.slotId(),
                    alert.source(), alert.type(), alert.message());
        }).toList();
    }

    private static String required(String value) {
        require(value != null && !value.isBlank());
        return value;
    }

    private static <T extends Enum<T>> T status(Class<T> type, String value) {
        try {
            required(value);
            require(value.equals(value.toLowerCase(Locale.ROOT)));
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid();
        }
    }

    private static URI parseUri(String value) {
        try {
            return URI.create(value);
        } catch (IllegalArgumentException e) {
            throw invalid();
        }
    }

    private static void require(boolean valid) {
        if (!valid) throw invalid();
    }

    private static PlatformException invalid() {
        return new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator returned a response outside the lab contract.");
    }
}

