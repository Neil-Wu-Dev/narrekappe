package com.narrekappe.backend.integrations.orchestrator;

import java.util.List;

public final class OrchestratorPayloads {
    private OrchestratorPayloads() {}

    public record Start(String attemptId, String studentId, String templateId) {}
    public record Lab(String attemptId, String slotId, String labStatus, Vm studentVM, Vm targetVM,
                      String connectUrl) {}
    public record Vm(String status, Integer cpu) {}
    public record Monitoring(Slots slots, Server server, List<Lab> labs) {}
    public record Slots(Integer total, Integer used, Integer free) {}
    public record Server(Integer cpu, Integer ram, Integer storage) {}
    public record Alerts(List<Alert> alerts) {}
    public record Alert(String alertId, String attemptId, String slotId, String source, String type, String message) {}
}

