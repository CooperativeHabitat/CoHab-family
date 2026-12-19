package by.magofrays.integration;

import jakarta.persistence.EntityManagerFactory;
import liquibase.exception.LiquibaseException;
import liquibase.integration.spring.SpringLiquibase;
import org.hibernate.SessionFactory;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

final class CoHabDatabaseTestHelper {
    private final JdbcClient jdbc;
    private final RedisConnectionFactory redis;
    private final SpringLiquibase liquibase;
    private final StringRedisTemplate redisStrings;
    private final EntityManagerFactory entityManagerFactory;

    CoHabDatabaseTestHelper(JdbcClient jdbc, RedisConnectionFactory redis, SpringLiquibase liquibase,
                            StringRedisTemplate redisStrings, EntityManagerFactory entityManagerFactory) {
        this.jdbc = jdbc;
        this.redis = redis;
        this.liquibase = liquibase;
        this.redisStrings = redisStrings;
        this.entityManagerFactory = entityManagerFactory;
    }

    void reset() {
        jdbc.sql("truncate table member cascade").update();
        try (var connection = redis.getConnection()) {
            connection.serverCommands().flushDb();
        }
    }

    void setTaskState(UUID taskId, LocalDateTime dueDate, boolean marked, Boolean checked) {
        jdbc.sql("update task set due_date = :deadline, is_marked = :marked, is_checked = :checked where id = :id")
                .param("id", taskId).param("deadline", dueDate).param("marked", marked)
                .param("checked", checked, Types.BOOLEAN).update();
    }

    void expireInvitation(UUID familyId) {
        jdbc.sql("update invitation set expires_at = :expiresAt where family_id = :familyId")
                .param("expiresAt", LocalDateTime.now().minusMinutes(1)).param("familyId", familyId).update();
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

    String cachedFamilyAccesses(UUID familyId, UUID memberId) {
        return redisStrings.opsForValue().get("family:accesses::" + familyId + ':' + memberId);
    }

    <T> QueryResult<T> measureQueries(Supplier<T> request) {
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean previouslyEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        long before = statistics.getPrepareStatementCount();
        try {
            var result = request.get();
            return new QueryResult<>(result, statistics.getPrepareStatementCount() - before);
        } finally {
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
    }

    void revokeVerifiedAuthority(String username) {
        jdbc.sql("""
                delete from global_authorities_mapping mapping using member m, global_authority a
                where mapping.member_id = m.id and mapping.global_authority_id = a.id
                    and m.username = :username and a.name = 'VERIFIED_USER'
                """).param("username", username).update();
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

    Instant refreshSessionExpiry(UUID memberId) {
        return jdbc.sql("select expires_at from refresh_session where member_id = :memberId")
                .param("memberId", memberId).query(OffsetDateTime.class).single().toInstant();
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

    record QueryResult<T>(T result, long statements) {
    }

    record AppliedChange(String id, String author, String filename, String md5sum) {
    }
}
