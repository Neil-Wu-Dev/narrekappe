package com.narrekappe.backend.repositories.persistence;

import com.narrekappe.backend.mappers.PersistenceMapper;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

public final class JpaPlatformRepository implements AssignmentRepository, AttemptRepository, LabRepository {
    private static final String SCOPED_ATTEMPTS = """
            from AttemptRow a join AssignmentRow entry on entry.id = a.assignmentId
            where entry.workspaceId = :space
            """;
    private final EntityManager db;
    private final PersistenceMapper mapper;
    private final JdbcClient jdbc;

    public JpaPlatformRepository(EntityManager db, PersistenceMapper mapper, JdbcClient jdbc) {
        this.db = db;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    @Override public Optional<Assignment> assignment(UUID scope, UUID id, boolean lock) {
        var entries = db.createQuery("from AssignmentRow where id = :id and workspaceId = :space and deletedAt is null", Rows.CatalogEntry.class)
                .setParameter("id", id).setParameter("space", scope)
                .setLockMode(lock ? LockModeType.PESSIMISTIC_WRITE : LockModeType.NONE).getResultList();
        return entries.stream().findFirst()
                .map(entry -> mapper.assignment(db.find(Rows.Revision.class, entry.currentRevisionId))
                        .withTopic(new Topic(entry.topicName)));
    }

    @Override public List<Assignment> assignments(UUID scope, boolean publishedOnly) {
        return db.createQuery("""
                select r, a.topicName from RevisionRow r join AssignmentRow a on a.currentRevisionId = r.id
                where a.workspaceId = :space and a.deletedAt is null and (:all = true or r.published = true)
                order by r.title, r.assignmentId
                """, Object[].class).setParameter("space", scope).setParameter("all", !publishedOnly)
                .getResultList().stream().map(row -> mapper.assignment((Rows.Revision) row[0])
                        .withTopic(new Topic((String) row[1]))).toList();
    }

    @Override public Assignment save(UUID scope, Assignment model) {
        var entry = db.find(Rows.CatalogEntry.class, model.id());
        if (entry == null) {
            entry = new Rows.CatalogEntry();
            entry.id = model.id();
            entry.workspaceId = scope;
            entry.currentRevisionId = model.revisionId();
            entry.topicName = model.topic();
            db.persist(entry);
        } else {
            if (!scope.equals(entry.workspaceId) || entry.deletedAt != null) throw Workspace.inaccessible();
            entry.currentRevisionId = model.revisionId();
            entry.topicName = model.topic();
        }
        db.persist(mapper.revision(model));
        return model;
    }

    @Override public void retire(UUID scope, Assignment assignment) {
        var entry = db.find(Rows.CatalogEntry.class, assignment.id());
        if (!scope.equals(entry.workspaceId)) throw Workspace.inaccessible();
        entry.topicName = null;
        entry.deletedAt = Instant.now();
    }

    @Override public List<Topic> topics(UUID scope) {
        return jdbc.sql("select name from workspace_topic where workspace_id = ? order by name")
                .param(scope).query((rs, row) -> new Topic(rs.getString("name"))).list();
    }

    @Override public boolean addTopic(UUID scope, Topic topic) {
        return jdbc.sql("insert into workspace_topic(workspace_id, name) values (?, ?) on conflict do nothing")
                .params(scope, topic.name()).update() == 1;
    }

    @Override public boolean topicInUse(UUID scope, Topic topic) {
        return jdbc.sql("select exists(select 1 from assignment where workspace_id = ? and topic_name = ?)")
                .params(scope, topic.name()).query(Boolean.class).single();
    }

    @Override public boolean removeTopic(UUID scope, Topic topic) {
        return jdbc.sql("delete from workspace_topic where workspace_id = ? and name = ?")
                .params(scope, topic.name()).update() == 1;
    }

    @Override public boolean hasOpenLabs(UUID scope) {
        return db.createQuery("select count(a) " + SCOPED_ATTEMPTS + " and " + OPEN_LAB, Long.class)
                .setParameter("space", scope).setParameter("stopped", LabSession.Status.STOPPED).getSingleResult() > 0;
    }

    @Override public Optional<Attempt> attempt(UUID scope, UUID id, boolean lock) {
        return db.createQuery("select a " + SCOPED_ATTEMPTS + " and a.id = :id", Rows.AttemptRow.class)
                .setParameter("space", scope).setParameter("id", id)
                .setLockMode(lock ? LockModeType.PESSIMISTIC_WRITE : LockModeType.NONE)
                .getResultList().stream().findFirst().map(mapper::attempt);
    }

    @Override public Optional<Attempt> existing(UUID scope, UUID studentId, UUID assignmentId) {
        return db.createQuery("select a " + SCOPED_ATTEMPTS + " and a.studentId = :student and a.assignmentId = :assignment",
                Rows.AttemptRow.class).setParameter("space", scope).setParameter("student", studentId)
                .setParameter("assignment", assignmentId).getResultList().stream().findFirst().map(mapper::attempt);
    }

    @Override public List<Attempt> attempts(UUID scope, UUID studentId) {
        return db.createQuery("select a " + SCOPED_ATTEMPTS + " and a.studentId = :student order by a.startedAt desc",
                Rows.AttemptRow.class).setParameter("space", scope).setParameter("student", studentId)
                .getResultList().stream().map(mapper::attempt).toList();
    }

    @Override public List<Attempt> attempts(UUID scope) {
        return db.createQuery("select a " + SCOPED_ATTEMPTS + " order by a.startedAt desc", Rows.AttemptRow.class)
                .setParameter("space", scope).getResultList().stream().map(mapper::attempt).toList();
    }

    @Override public Set<String> labIdentifiers(UUID scope) {
        return db.createQuery("select a.id " + SCOPED_ATTEMPTS + " and a.revision.kind = :kind", UUID.class)
                .setParameter("space", scope).setParameter("kind", Assignment.Type.PRACTICAL)
                .getResultList().stream().map(UUID::toString).collect(Collectors.toUnmodifiableSet());
    }

    @Override public List<UUID> openLabIds(UUID scope, UUID student) {
        return db.createQuery("select a.id " + SCOPED_ATTEMPTS + " and a.studentId = :student and " + OPEN_LAB,
                UUID.class).setParameter("space", scope).setParameter("student", student)
                .setParameter("stopped", LabSession.Status.STOPPED).getResultList();
    }

    private static final String OPEN_LAB = """
            exists (select 1 from LabRow l where l.attemptId = a.id
                and (l.pendingOperation is not null or l.labStatus <> :stopped))
            """;

    @Override public Attempt save(Attempt model) {
        var row = db.find(Rows.AttemptRow.class, model.id());
        if (row == null) {
            row = new Rows.AttemptRow();
            row.revision = db.find(Rows.Revision.class, model.assignment().revisionId());
            mapper.attempt(model, row);
            db.persist(row);
        } else {
            mapper.attempt(model, row);
        }
        return model;
    }

    @Override public LabRecord lab(UUID attemptId) {
        var row = db.find(Rows.Lab.class, attemptId);
        return row == null ? new LabRecord(attemptId, null, null, null) : mapper.lab(row);
    }

    @Override public void save(LabRecord model) {
        var row = db.find(Rows.Lab.class, model.attemptId());
        if (row == null) {
            row = new Rows.Lab();
            mapper.lab(model, row);
            db.persist(row);
        } else {
            mapper.lab(model, row);
        }
    }
}
