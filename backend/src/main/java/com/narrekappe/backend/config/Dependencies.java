package com.narrekappe.backend.config;

import com.narrekappe.backend.integrations.orchestrator.*;
import com.narrekappe.backend.mappers.*;
import com.narrekappe.backend.repositories.interfaces.*;
import com.narrekappe.backend.repositories.persistence.*;
import com.narrekappe.backend.services.*;
import com.narrekappe.backend.services.interfaces.*;
import jakarta.persistence.EntityManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
class Dependencies {
    @Bean PlatformMapper platformMapper() { return new PlatformMapper(); }
    @Bean PersistenceMapper persistenceMapper() { return new PersistenceMapper(); }
    @Bean OrchestratorMapper orchestratorMapper() { return new OrchestratorMapper(); }

    @Bean JpaPlatformRepository platformRepository(EntityManager db, GuestRows guests, PersistenceMapper mapper) {
        return new JpaPlatformRepository(db, guests, mapper);
    }

    @Bean ActorContextProvider actorContextProvider(ActorRepository actors) {
        return new GuestActorContextProvider(actors);
    }

    @Bean CatalogService catalogService(AssignmentRepository assignments) {
        return new AssignmentCatalog(assignments);
    }

    @Bean LearningService learningService(ActorRepository actors, AssignmentRepository assignments,
                                           AttemptRepository attempts, LabRepository labs) {
        return new Learning(actors, assignments, attempts, labs);
    }

    @Bean LabStateStore labStateStore(AttemptRepository attempts, LabRepository labs) {
        return new PersistedLabState(attempts, labs);
    }

    @Bean LabService labService(LabStateStore state, OrchestratorGateway orchestrator) {
        return new Labs(state, orchestrator);
    }

    @Bean InfrastructureService infrastructureService(OrchestratorGateway orchestrator) {
        return new Infrastructure(orchestrator);
    }

    @Bean OrchestratorGateway orchestratorGateway(JsonMapper json, OrchestratorMapper mapper,
            @Value("${narrekappe.orchestrator.base-url}") String address,
            @Value("${narrekappe.orchestrator.api-token}") String token,
            @Value("${narrekappe.orchestrator.timeout}") Duration timeout) {
        URI base = address.isBlank() ? null : URI.create(address.strip());
        if (base != null && (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null
                || base.getUserInfo() != null || base.getQuery() != null || base.getFragment() != null
                || !base.getPath().isEmpty() && !base.getPath().equals("/"))) {
            throw new IllegalArgumentException("ORCHESTRATOR_BASE_URL must be an HTTPS origin, with an optional port.");
        }
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("ORCHESTRATOR_TIMEOUT must be positive.");
        }
        if (!token.isBlank() && token.chars().anyMatch(c -> c < 33 || c > 126)) {
            throw new IllegalArgumentException("ORCHESTRATOR_API_TOKEN must be a single printable token.");
        }
        var client = HttpClient.newBuilder().connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER).build();
        return new HttpOrchestratorGateway(client, json, mapper, base, token, timeout);
    }
}

