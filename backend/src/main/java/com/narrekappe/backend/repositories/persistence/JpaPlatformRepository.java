package com.narrekappe.backend.repositories.persistence;

import com.narrekappe.backend.mappers.PersistenceMapper;
import com.narrekappe.backend.models.*;
import com.narrekappe.backend.repositories.interfaces.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class JpaPlatformRepository implements ActorRepository, AssignmentRepository, AttemptRepository, LabRepository {
    private final EntityManager db;
    private final GuestRows guests;
    private final PersistenceMapper mapper;

    public JpaPlatformRepository(EntityManager db, GuestRows guests, PersistenceMapper mapper) {
        this.db = db;
        this.guests = guests;
        this.mapper = mapper;
    }

    private <T> T find(Class<T> type, UUID id, boolean lock) {
        return db.find(type, id, lock ? LockModeType.PESSIMISTIC_WRITE : LockModeType.NONE);
    }

    @Override public Optional<GuestSession> session(UUID id, boolean lock) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(find(Rows.Guest.class, id, lock)).map(mapper::guest);
    }

    @Override public List<GuestSession> students() {
        return guests.findAllByOrderByCreatedAt().stream().map(mapper::guest).toList();
    }

    @Override public GuestSession save(GuestSession model) {
        var row = find(Rows.Guest.class, model.id(), false);
        if (row == null) {
            row = new Rows.Guest();
            mapper.guest(model, row);
            db.persist(row);
        } else {
            mapper.guest(model, row);
        }
        return model;
    }

    @Override public Optional<Assignment> assignment(UUID id, boolean lock) {
        var entry = find(Rows.CatalogEntry.class, id, lock);
        return entry == null ? Optional.empty()
                : Optional.of(mapper.assignment(db.find(Rows.Revision.class, entry.currentRevisionId)));
    }

    @Override public List<Assignment> assignments(boolean publishedOnly) {
        return db.createQuery("""
                select r from RevisionRow r join AssignmentRow a on a.currentRevisionId = r.id
                where (:all = true or r.published = true) order by r.title, r.assignmentId
                """, Rows.Revision.class).setParameter("all", !publishedOnly)
                .getResultList().stream().map(mapper::assignment).toList();
    }

    @Override public Assignment save(Assignment model) {
        var entry = find(Rows.CatalogEntry.class, model.id(), false);
        if (entry == null) {
            entry = new Rows.CatalogEntry();
            entry.id = model.id();
            entry.currentRevisionId = model.revisionId();
            db.persist(entry);
        } else {
            entry.currentRevisionId = model.revisionId();
        }
        db.persist(mapper.revision(model));
        return model;
    }

    @Override public Optional<Attempt> attempt(UUID id, boolean lock) {
        return Optional.ofNullable(find(Rows.AttemptRow.class, id, lock)).map(mapper::attempt);
    }

    @Override public Optional<Attempt> existing(UUID studentId, UUID assignmentId) {
        return db.createQuery("""
                select a from AttemptRow a where a.studentId = :student and a.assignmentId = :assignment
                """, Rows.AttemptRow.class).setParameter("student", studentId)
                .setParameter("assignment", assignmentId).getResultList().stream().findFirst().map(mapper::attempt);
    }

    @Override public List<Attempt> attempts(UUID studentId) {
        return db.createQuery("select a from AttemptRow a where a.studentId = :student order by a.startedAt desc",
                Rows.AttemptRow.class).setParameter("student", studentId)
                .getResultList().stream().map(mapper::attempt).toList();
    }

    @Override public List<Attempt> attempts() {
        return db.createQuery("select a from AttemptRow a order by a.startedAt desc", Rows.AttemptRow.class)
                .getResultList().stream().map(mapper::attempt).toList();
    }

    @Override public Attempt save(Attempt model) {
        var row = find(Rows.AttemptRow.class, model.id(), false);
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
        var row = find(Rows.Lab.class, attemptId, false);
        return row == null ? new LabRecord(attemptId, null, null, null) : mapper.lab(row);
    }

    @Override public void save(LabRecord model) {
        var row = find(Rows.Lab.class, model.attemptId(), false);
        if (row == null) {
            row = new Rows.Lab();
            mapper.lab(model, row);
            db.persist(row);
        } else {
            mapper.lab(model, row);
        }
    }
}

