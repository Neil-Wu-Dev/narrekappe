package com.narrekappe.backend.mappers;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.integrations.orchestrator.OrchestratorPayloads.*;
import com.narrekappe.backend.models.LabSession;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class OrchestratorMapperTests {
    private final JsonMapper json = JsonMapper.builder().build();
    private final OrchestratorMapper mapper = new OrchestratorMapper();

    @Test
    void preservesTheStartRequestFieldsAndPartialLifecycleResponses() {
        var attemptId = UUID.randomUUID();
        var studentId = UUID.randomUUID();
        var payload = json.readTree(json.writeValueAsString(mapper.launch(
                new LabSession.Launch(attemptId, studentId, "template-key"))));
        assertEquals(3, payload.size());
        assertEquals(attemptId.toString(), payload.get("attemptId").asString());
        assertEquals(studentId.toString(), payload.get("studentId").asString());
        assertEquals("template-key", payload.get("templateId").asString());

        var starting = mapper.lab(attemptId.toString(), json.readValue("""
                {"slotId":"slot-07","labStatus":"starting","studentVM":{"status":"creating"},"targetVM":{"status":"creating"}}
                """, Lab.class), true, true, true);
        var ready = starting.update(mapper.lab(attemptId.toString(), json.readValue("""
                {"labStatus":"ready","studentVM":{"status":"running"},"targetVM":{"status":"running"},
                 "connectUrl":"https://training.example.invalid/connect/abc"}
                """, Lab.class), false, true, true));
        assertTrue(ready.canConnect());
        assertEquals("slot-07", ready.slotId());

        var reset = ready.update(mapper.lab(attemptId.toString(), json.readValue("""
                {"labStatus":"resetting","targetVM":{"status":"resetting"}}
                """, Lab.class), false, false, true));
        assertEquals(ready.studentVM(), reset.studentVM());
        assertEquals("slot-07", reset.slotId());
        assertNull(reset.connectUrl());

        var stop = reset.update(mapper.lab(attemptId.toString(), json.readValue("""
                {"labStatus":"stopping"}
                """, Lab.class), false, false, false));
        assertEquals(LabSession.Status.STOPPING, stop.labStatus());
        assertEquals("slot-07", stop.slotId());
    }

    @Test
    void readsMetricsAndAlertsAndRejectsInvalidCapacity() {
        var data = json.readValue("""
                {"slots":{"total":30,"used":1,"free":29},"server":{"cpu":45,"ram":60,"storage":35},
                 "labs":[{"attemptId":"att-001","slotId":"slot-07","labStatus":"ready",
                 "studentVM":{"status":"running","cpu":25},"targetVM":{"status":"running"}}]}
                """, Monitoring.class);
        var monitoring = mapper.monitoring(data);
        assertEquals(29, monitoring.slots().free());
        assertEquals(35, monitoring.server().storage());
        assertEquals(25, monitoring.labs().get(0).studentVM().cpu());
        assertEquals("att-001", monitoring.labs().get(0).attemptId());
        assertThrows(PlatformException.class, () ->
                mapper.monitoring(new Monitoring(new Slots(30, 1, 30), data.server(), data.labs())));

        var alerts = mapper.alerts(json.readValue("""
                {"alerts":[{"alertId":"alert-001","attemptId":"att-001","slotId":"slot-07","source":"proxmox",
                 "type":"vm_error","message":"Target VM failed to start"}]}
                """, Alerts.class));
        assertEquals("vm_error", alerts.get(0).type());
        assertTrue(alerts.get(0).belongsToLab("att-001"));
    }
}

