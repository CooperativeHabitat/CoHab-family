package by.magofrays.integration;

import liquibase.exception.LiquibaseException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseSchemaIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabDatabaseTestHelper database;

    @Test
    void shouldPreserveTheBaselineWhenLiquibaseRunsAgain() throws LiquibaseException {
        var history = database.migrationHistory();
        var baseTables = List.of("member", "personal_info", "family", "family_member",
                "role", "family_member_roles", "task");

        database.runMigrations();

        assertThat(history.getFirst().id()).isEqualTo("init");
        assertThat(history.getFirst().author()).isEqualTo("magofrays");
        assertThat(history.getFirst().filename()).isEqualTo("db/1.0/01-create-table.sql");
        assertThat(database.migrationHistory()).isEqualTo(history);
        assertThat(database.publicTables()).containsAll(baseTables);
    }
}
