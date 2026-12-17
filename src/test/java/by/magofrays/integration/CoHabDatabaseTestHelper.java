package by.magofrays.integration;

import by.magofrays.entity.SuperRole;
import liquibase.exception.LiquibaseException;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.Types;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

final class CoHabDatabaseTestHelper {
    private final JdbcClient jdbc;
    private final RedisConnectionFactory redis;
    private final SpringLiquibase liquibase;

    CoHabDatabaseTestHelper(JdbcClient jdbc, RedisConnectionFactory redis, SpringLiquibase liquibase) {
        this.jdbc = jdbc;
        this.redis = redis;
        this.liquibase = liquibase;
    }

    void reset() {
        jdbc.sql("truncate table member, global_authority cascade").update();
        try (var connection = redis.getConnection()) {
            connection.serverCommands().flushDb();
        }
    }

    void setTaskState(UUID taskId, LocalDateTime dueDate, boolean marked, Boolean checked) {
        jdbc.sql("update task set due_date = :deadline, is_marked = :marked, is_checked = :checked where id = :id")
                .param("id", taskId).param("deadline", dueDate).param("marked", marked)
                .param("checked", checked, Types.BOOLEAN).update();
    }

    FamilyRows familyRows(UUID familyId) {
        return jdbc.sql("""
                select (select count(*) from family where id = :familyId) as families,
                       (select count(*) from family_member where family_id = :familyId) as memberships,
                       (select count(*) from role where family_id = :familyId) as roles,
                       (select count(*) from invitation where family_id = :familyId) as invitations
                """).param("familyId", familyId).query(FamilyRows.class).single();
    }

    boolean taskExists(UUID id) {
        return jdbc.sql("select exists(select 1 from task where id = :id)").param("id", id)
                .query(Boolean.class).single();
    }

    void setSuperRole(String username, SuperRole role) {
        jdbc.sql("update member set super_role = :role where username = :username")
                .param("role", role.ordinal()).param("username", username).update();
    }

    void expireRefreshSessions(UUID memberId) {
        jdbc.sql("update refresh_session set expires_at = :expiresAt where member_id = :memberId")
                .param("expiresAt", OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(1))
                .param("memberId", memberId).update();
    }

    List<String> refreshTokenHashes(UUID memberId) {
        return jdbc.sql("select token_hash from refresh_session where member_id = :memberId")
                .param("memberId", memberId).query(String.class).list();
    }

    List<AppliedChange> migrationHistory() {
        return jdbc.sql("select id, author, filename, md5sum from databasechangelog order by orderexecuted")
                .query(AppliedChange.class).list();
    }

    List<String> publicTables() {
        return jdbc.sql("""
                select table_name from information_schema.tables
                where table_schema = 'public' and table_type = 'BASE TABLE'
                """).query(String.class).list();
    }

    void runMigrations() throws LiquibaseException {
        liquibase.afterPropertiesSet();
    }

    record FamilyRows(int families, int memberships, int roles, int invitations) {
    }

    record AppliedChange(String id, String author, String filename, String md5sum) {
    }
}
