package com.narrekappe.backend.models;

import com.narrekappe.backend.exceptions.PlatformException;
import java.util.List;
import static com.narrekappe.backend.exceptions.PlatformException.Code.ORCHESTRATOR_INVALID_RESPONSE;

public record TrainingEnvironment(Slots slots, Server server, List<LabSession> labs) {
    public TrainingEnvironment {
        require(slots != null && server != null && labs != null && labs.stream().noneMatch(lab -> lab == null));
        labs = List.copyOf(labs);
        labs.forEach(LabSession::requireMonitoringMetrics);
    }

    public record Slots(int total, int used, int free) {
        public Slots {
            require(total >= 0 && used >= 0 && free >= 0 && total - used == free);
        }
    }

    public record Server(int cpu, int ram, int storage) {
        public Server {
            require(isPercentage(cpu) && isPercentage(ram) && isPercentage(storage));
        }
    }

    static boolean isPercentage(int value) {
        return value >= 0 && value <= 100;
    }

    private static void require(boolean valid) {
        if (!valid) throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator reported invalid monitoring metrics.");
    }
}

