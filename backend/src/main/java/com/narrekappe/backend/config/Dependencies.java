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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class Dependencies {
    @Bean PlatformMapper platformMapper() { return new PlatformMapper(); }
    @Bean PersistenceMapper persistenceMapper() { return new PersistenceMapper(); }
    @Bean OrchestratorMapper orchestratorMapper() { return new OrchestratorMapper(); }

    @Bean JpaPlatformRepository platformRepository(EntityManager db, PersistenceMapper mapper, JdbcClient jdbc) {
        return new JpaPlatformRepository(db, mapper, jdbc);
    }

    @Bean IdentityRepository identityRepository(JdbcClient db) { return new JdbcIdentityRepository(db); }

    @Bean ActorContextProvider actorContextProvider(IdentityRepository identity, PlatformTransactionManager manager) {
        var passwords = new Pbkdf2PasswordEncoder("", 16, 600_000, Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        return new Authentication(identity, passwords, new TransactionTemplate(manager));
    }

    @Bean WorkspaceAccess workspaceAccess(IdentityRepository identity) { return new WorkspaceAccess(identity); }

    @Bean WorkspaceService workspaceService(IdentityRepository identity, AttemptRepository attempts,
                                             WorkspaceAccess access, LabService labs) {
        return new WorkspaceManagement(identity, attempts, access, labs);
    }

    @Bean LabCleanup labCleanup(WorkspaceService workspaces) { return new LabCleanup(workspaces); }

    @Bean CatalogService catalogService(AssignmentRepository assignments, WorkspaceAccess access) {
        return new AssignmentCatalog(assignments, access);
    }

    @Bean LearningService learningService(IdentityRepository identity, WorkspaceAccess access,
                                          AssignmentRepository assignments, AttemptRepository attempts, LabRepository labs) {
        return new Learning(identity, access, assignments, attempts, labs);
    }

    @Bean LabStateStore labStateStore(AttemptRepository attempts, LabRepository labs, WorkspaceAccess access) {
        return new PersistedLabState(attempts, labs, access);
    }

    @Bean LabService labService(LabStateStore state, OrchestratorGateway orchestrator) {
        return new Labs(state, orchestrator);
    }

    @Bean InfrastructureService infrastructureService(OrchestratorGateway orchestrator, WorkspaceAccess access,
                                                       AttemptRepository attempts) {
        return new Infrastructure(orchestrator, access, attempts);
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

