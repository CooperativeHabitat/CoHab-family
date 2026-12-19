package by.magofrays.integration;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.jpa.show-sql=false"
})
@Import(IntegrationTestConfiguration.class)
abstract class AbstractIntegrationTest {
    @Autowired
    private CoHabDatabaseTestHelper database;

    @BeforeEach
    void resetState() {
        database.reset();
    }
}
