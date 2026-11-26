package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.net.URI;
import java.util.UUID;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public record LabSession(String attemptId, String slotId, Status labStatus, StudentVm studentVM,
                         TargetVm targetVM, URI connectUrl) {
    public enum Status { STARTING, READY, STOPPING, STOPPED, RESETTING, FAILED }
    public enum StudentStatus { CREATING, RUNNING, STOPPED, ERROR }
    public enum TargetStatus { CREATING, RUNNING, RESETTING, STOPPED, ERROR }
    public enum Operation { START, STOP, RESET }

    public LabSession {
        if (attemptId == null || attemptId.isBlank() || labStatus == null) {
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "A lab status requires an attempt ID and lifecycle state.");
        }
        if (labStatus != Status.READY) {
            connectUrl = null;
        } else if (connectUrl != null && (!"https".equalsIgnoreCase(connectUrl.getScheme())
                || connectUrl.getHost() == null || connectUrl.getUserInfo() != null)) {
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "The lab connection URL must use HTTPS.");
        }
    }

    public record StudentVm(StudentStatus status, Integer cpu) {
        public StudentVm {
            if (status == null || cpu != null && !TrainingEnvironment.isPercentage(cpu)) {
                throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator reported an invalid student VM state or CPU usage.");
            }
        }

        public boolean running() {
            return status == StudentStatus.RUNNING;
        }
    }

    public record TargetVm(TargetStatus status) {
        public TargetVm {
            if (status == null) {
                throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator omitted the target VM state.");
            }
        }

        public boolean running() {
            return status == TargetStatus.RUNNING;
        }
    }

    public boolean canConnect() {
        return labStatus == Status.READY && studentVM != null && studentVM.running()
                && targetVM != null && targetVM.running() && connectUrl != null;
    }

    public boolean stopped() {
        return labStatus == Status.STOPPED;
    }

    public boolean canStop() {
        return labStatus == Status.STARTING || labStatus == Status.READY
                || labStatus == Status.RESETTING || labStatus == Status.FAILED;
    }

    public boolean canReset() {
        return labStatus == Status.READY && studentVM != null && targetVM != null && studentVM.running();
    }

    public LabSession update(LabSession response) {
        requireSameAttempt(response.attemptId);
        return new LabSession(attemptId, response.slotId == null ? slotId : response.slotId,
                response.labStatus, response.studentVM == null ? studentVM : response.studentVM,
                response.targetVM == null ? targetVM : response.targetVM, response.connectUrl);
    }

    void requireSameAttempt(String id) {
        if (!attemptId.equals(id)) {
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator reported a different lab attempt.");
        }
    }

    void requireMonitoringMetrics() {
        if (slotId == null || slotId.isBlank() || studentVM == null || studentVM.cpu() == null || targetVM == null) {
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "A monitored lab requires a slot, VM states and student VM CPU usage.");
        }
    }

    boolean confirms(Operation operation) {
        return switch (operation) {
            case START -> !stopped();
            case STOP -> labStatus == Status.STOPPING || stopped();
            case RESET -> labStatus == Status.RESETTING;
        };
    }

    public record Launch(UUID attemptId, UUID studentId, String templateId) {
        public Launch {
            if (attemptId == null || studentId == null || templateId == null || templateId.isBlank()) {
                throw new PlatformException(INVALID_INPUT, "A lab launch requires an attempt, student and VM template.");
            }
        }
    }

    public record Command(UUID attemptId, UUID requestId, Operation operation) {
        public Command {
            if (attemptId == null || requestId == null || operation == null) {
                throw new PlatformException(INVALID_INPUT, "A lab command requires an attempt, request ID and operation.");
            }
        }
    }
}

