package com.narrekappe.backend.integrations.orchestrator;

import com.narrekappe.backend.exceptions.PlatformException;
import com.narrekappe.backend.mappers.OrchestratorMapper;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.integrations.orchestrator.OrchestratorPayloads.*;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import javax.net.ssl.SSLHandshakeException;
import tools.jackson.databind.json.JsonMapper;
import static com.narrekappe.backend.exceptions.PlatformException.Code.*;

public final class HttpOrchestratorGateway implements OrchestratorGateway {
    private final HttpClient http;
    private final JsonMapper json;
    private final OrchestratorMapper mapper;
    private final URI baseUrl;
    private final String token;
    private final Duration timeout;

    public HttpOrchestratorGateway(HttpClient http, JsonMapper json, OrchestratorMapper mapper,
                                   URI baseUrl, String token, Duration timeout) {
        this.http = http;
        this.json = json;
        this.mapper = mapper;
        this.baseUrl = baseUrl;
        this.token = token;
        this.timeout = timeout;
    }

    @Override public LabSession start(LabSession.Launch launch) {
        return mapper.lab(launch.attemptId().toString(), request("POST", "/labs", mapper.launch(launch), 202, Lab.class),
                true, true, true);
    }

    @Override public LabSession status(UUID id) {
        return mapper.lab(id.toString(), request("GET", "/labs/" + id, null, 200, Lab.class), false, true, true);
    }

    @Override public LabSession stop(UUID id) {
        return mapper.lab(id.toString(), request("POST", "/labs/" + id + "/stop", null, 202, Lab.class),
                false, false, false);
    }

    @Override public LabSession reset(UUID id) {
        return mapper.lab(id.toString(), request("POST", "/labs/" + id + "/reset", null, 202, Lab.class),
                false, false, true);
    }

    @Override public TrainingEnvironment monitoring() {
        return mapper.monitoring(request("GET", "/monitoring", null, 200, Monitoring.class));
    }

    @Override public List<InfrastructureAlert> alerts() {
        return mapper.alerts(request("GET", "/alerts", null, 200, Alerts.class));
    }

    private <T> T request(String method, String path, Object payload, int expected, Class<T> type) {
        if (baseUrl == null || token.isBlank()) {
            throw new PlatformException(ORCHESTRATOR_NOT_CONFIGURED, "Orchestrator HTTPS URL and API token are not configured.");
        }
        var builder = HttpRequest.newBuilder(baseUrl.resolve(path)).timeout(timeout)
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json");
        var body = HttpRequest.BodyPublishers.noBody();
        if (payload != null) {
            builder.header("Content-Type", "application/json");
            body = HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload));
        }

        HttpResponse<String> response;
        try {
            response = http.send(builder.method(method, body).build(), HttpResponse.BodyHandlers.ofString());
        } catch (HttpConnectTimeoutException | ConnectException | SSLHandshakeException error) {
            throw new PlatformException(ORCHESTRATOR_CONNECTION_FAILED, "Could not establish an HTTPS connection to Orchestrator.");
        } catch (HttpTimeoutException error) {
            throw new PlatformException(ORCHESTRATOR_TIMEOUT, "Orchestrator did not respond before the timeout.");
        } catch (IOException error) {
            throw new PlatformException(ORCHESTRATOR_UNREACHABLE, "The connection to Orchestrator failed.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new PlatformException(ORCHESTRATOR_UNREACHABLE, "The Orchestrator request was interrupted.");
        }

        int code = response.statusCode();
        if (code != expected) {
            if (code == 404 && path.startsWith("/labs/")) {
                throw new PlatformException(LAB_NOT_FOUND, "Orchestrator reports no lab for this attempt.");
            }
            if (code == 409 || code == 429) {
                throw new PlatformException(CONFLICT, "Orchestrator declined the request due to capacity or lab state (HTTP " + code + ").");
            }
            if (code >= 400 && code < 500 && code != 408) {
                throw new PlatformException(ORCHESTRATOR_REJECTED, "Orchestrator rejected the request (HTTP " + code + ").");
            }
            if (code == 408 || code == 504) {
                throw new PlatformException(ORCHESTRATOR_TIMEOUT, "The Orchestrator request timed out (HTTP " + code + ").");
            }
            if (code >= 500) {
                throw new PlatformException(ORCHESTRATOR_UNREACHABLE, "Orchestrator returned HTTP " + code + ".");
            }
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator returned unexpected HTTP " + code + ".");
        }

        try {
            var result = json.readValue(response.body(), type);
            if (result != null) return result;
        } catch (tools.jackson.core.JacksonException error) {
            throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator returned an invalid JSON response.");
        }
        throw new PlatformException(ORCHESTRATOR_INVALID_RESPONSE, "Orchestrator returned an empty JSON response.");
    }
}

