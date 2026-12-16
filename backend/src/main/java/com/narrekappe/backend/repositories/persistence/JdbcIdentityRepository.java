package com.narrekappe.backend.repositories.persistence;

import com.narrekappe.backend.models.Account;
import com.narrekappe.backend.models.Workspace;
import com.narrekappe.backend.repositories.interfaces.IdentityRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

public final class JdbcIdentityRepository implements IdentityRepository {
    private final JdbcClient db;

    public JdbcIdentityRepository(JdbcClient db) { this.db = db; }

    private static Account readAccount(ResultSet rs) throws SQLException {
        return new Account(rs.getObject("id", UUID.class), rs.getString("name"),
                rs.getString("email"), Account.Role.valueOf(rs.getString("role")));
    }

    private static Workspace readWorkspace(ResultSet rs) throws SQLException {
        return new Workspace(rs.getObject("id", UUID.class), rs.getObject("owner_id", UUID.class),
                rs.getString("name"), rs.getString("owner_name"));
    }

    private static Workspace.Membership membership(ResultSet rs) throws SQLException {
        var removed = rs.getTimestamp("removed_at");
        return new Workspace.Membership(rs.getObject("workspace_id", UUID.class),
                rs.getObject("student_id", UUID.class), removed == null ? null : removed.toInstant(), rs.getBoolean("cleanup_pending"));
    }

    @Override public boolean register(Account a, String hash) {
        return db.sql("insert into platform_account values (?, ?, ?, ?, ?) on conflict (email) do nothing")
                .params(a.id(), a.name(), a.email(), a.role().name(), hash).update() == 1;
    }

    @Override public Optional<Credential> credential(String email) {
        return db.sql("select * from platform_account where email = ?").param(email)
                .query((rs, n) -> new Credential(readAccount(rs), rs.getString("password_hash"))).optional();
    }

    @Override public Optional<Account> account(UUID id) {
        return db.sql("select * from platform_account where id = ? and role <> 'LEGACY'").param(id)
                .query((rs, n) -> readAccount(rs)).optional();
    }

    @Override public Optional<Account> student(String email) {
        return db.sql("select * from platform_account where email = ? and role = 'STUDENT'").param(email)
                .query((rs, n) -> readAccount(rs)).optional();
    }

    @Override public boolean lockWorkspace(UUID id, boolean exclusive) {
        return db.sql("select id from workspace where id = ? and deleted_at is null"
                        + (exclusive ? " for update" : " for share")).param(id).query(UUID.class).optional().isPresent();
    }

    @Override public long pendingCount(UUID space) {
        return db.sql("select count(*) from membership where workspace_id = ? and cleanup_pending")
                .param(space).query(Long.class).single();
    }

    @Override public Account saveName(Account a) {
        db.sql("update platform_account set name = ? where id = ?").params(a.name(), a.id()).update();
        return a;
    }

    @Override public void openSession(String hash, UUID id, Instant expiresAt) {
        db.sql("insert into account_session values (?, ?, ?)").params(hash, id, expiresAt.atOffset(ZoneOffset.UTC)).update();
    }

    @Override public Optional<Account> authenticated(String hash, Instant now) {
        return db.sql("""
                select a.* from account_session s join platform_account a on a.id = s.account_id
                where s.token_hash = ? and s.expires_at > ? and a.role <> 'LEGACY'
                """).params(hash, now.atOffset(ZoneOffset.UTC)).query((rs, n) -> readAccount(rs)).optional();
    }

    @Override public void closeSession(String hash) {
        db.sql("delete from account_session where token_hash = ?").param(hash).update();
    }

    @Override public int consume(String bucket, Instant now, Instant end, int limit) {
        return db.sql("""
                insert into account_throttle values (:bucket, :end, 1)
                on conflict (bucket) do update
                set count = case when account_throttle.expires_at <= :now then 1 else account_throttle.count + 1 end,
                    expires_at = case when account_throttle.expires_at <= :now then :end else account_throttle.expires_at end
                where account_throttle.expires_at <= :now or account_throttle.count < :limit
                returning count
                """).param("bucket", bucket).param("now", now.atOffset(ZoneOffset.UTC))
                .param("end", end.atOffset(ZoneOffset.UTC)).param("limit", limit)
                .query(Integer.class).optional().orElse(limit + 1);
    }

    @Override public void purgeExpired(Instant now) {
        var cutoff = now.atOffset(ZoneOffset.UTC);
        db.sql("delete from account_session where expires_at <= ?").param(cutoff).update();
        db.sql("delete from account_throttle where expires_at <= ?").param(cutoff).update();
    }

    @Override public Workspace saveWorkspace(Workspace w) {
        db.sql("insert into workspace(id, owner_id, name) values (?, ?, ?) on conflict (id) do update set name = excluded.name")
                .params(w.id(), w.ownerId(), w.name()).update();
        return w;
    }

    @Override public void retireWorkspace(Workspace workspace, Instant deletedAt) {
        db.sql("update workspace set deleted_at = ? where id = ?")
                .params(deletedAt.atOffset(ZoneOffset.UTC), workspace.id()).update();
    }

    @Override public Optional<Workspace> workspace(UUID id) {
        if (id == null) return Optional.empty();
        return db.sql("select w.*, a.name as owner_name from workspace w join platform_account a on a.id = w.owner_id where w.id = ? and w.deleted_at is null")
                .param(id).query((rs, n) -> readWorkspace(rs)).optional();
    }

    @Override public List<Workspace> spaces(Account a) {
        String access = a.role() == Account.Role.ADMIN ? "w.owner_id = ?" : """
                exists (select 1 from membership m where m.workspace_id = w.id and m.student_id = ? and m.removed_at is null)
                """;
        return db.sql("select w.*, a.name as owner_name from workspace w join platform_account a on a.id = w.owner_id where "
                + "w.deleted_at is null and " + access + " order by w.name, w.id")
                .param(a.id()).query((rs, n) -> readWorkspace(rs)).list();
    }

    @Override public Optional<Workspace.Membership> membership(UUID space, UUID student, boolean lock) {
        return db.sql("select * from membership where workspace_id = ? and student_id = ?" + (lock ? " for update" : ""))
                .params(space, student).query((rs, n) -> membership(rs)).optional();
    }

    @Override public void saveMembership(Workspace.Membership m) {
        db.sql("""
                insert into membership values (?, ?, ?, ?) on conflict (workspace_id, student_id) do update
                set removed_at = excluded.removed_at, cleanup_pending = excluded.cleanup_pending
                """).params(m.workspaceId(), m.studentId(), m.removedAt() == null ? null : m.removedAt().atOffset(ZoneOffset.UTC),
                        m.cleanupPending()).update();
    }

    @Override public List<Account> members(UUID space) {
        return db.sql("""
                select a.* from membership m join platform_account a on a.id = m.student_id
                where m.workspace_id = ? and m.removed_at is null order by lower(a.name), a.email
                """).param(space).query((rs, n) -> readAccount(rs)).list();
    }

    @Override public List<Workspace.Membership> pendingCleanup() {
        return db.sql("select * from membership where cleanup_pending order by removed_at")
                .query((rs, n) -> membership(rs)).list();
    }
}
