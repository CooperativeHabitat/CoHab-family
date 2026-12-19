package by.magofrays.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.util.Base64;

@TestConfiguration(proxyBeanMethods = false)
@Import(CoHabDatabaseTestHelper.class)
class IntegrationTestConfiguration {
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:16-alpine");
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
        return new GenericContainer<>("redis:7.2-alpine").withExposedPorts(6379);
    }

    @Bean
    @ServiceConnection
    KafkaContainer kafka() {
        return new KafkaContainer("apache/kafka:4.0.2");
    }

    @Bean
    @Lazy
    CoHabApiTestHelper coHabApiTestHelper(@Value("${local.server.port}") int port) {
        return new CoHabApiTestHelper(RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port).build());
    }

    @Bean(destroyMethod = "close")
    GoogleOidcTestHelper googleOidcTestHelper() {
        return new GoogleOidcTestHelper();
    }

    @Bean
    DynamicPropertyRegistrar testSecurityProperties(GoogleOidcTestHelper google) throws GeneralSecurityException, IOException {
        var keyPair = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        var directory = Files.createTempDirectory("cohab-test-keys");
        directory.toFile().deleteOnExit();
        var publicKey = writePem(directory.resolve("public.pem"), "PUBLIC KEY", keyPair.getPublic().getEncoded());
        var privateKey = writePem(directory.resolve("private.pem"), "PRIVATE KEY", keyPair.getPrivate().getEncoded());
        return properties -> {
            properties.add("security.jwt.public-key", () -> publicKey.toUri().toString());
            properties.add("security.jwt.private-key", () -> privateKey.toUri().toString());
            properties.add("JWT_EXPIRES_AT", () -> "60m");
            properties.add("REFRESH_TOKEN_TTL", () -> "30d");
            properties.add("app.oauth2.google.issuer", google::issuer);
            properties.add("app.oauth2.google.token-uri", google::tokenUri);
            properties.add("app.oauth2.google.client-id", () -> GoogleOidcTestHelper.CLIENT_ID);
            properties.add("app.oauth2.google.client-secret", () -> GoogleOidcTestHelper.CLIENT_SECRET);
            properties.add("app.oauth2.google.redirect-uri", () -> GoogleOidcTestHelper.REDIRECT_URI);
        };
    }

    private Path writePem(Path file, String type, byte[] key) throws IOException {
        var encoded = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(key);
        Files.writeString(file, "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----\n");
        file.toFile().deleteOnExit();
        return file;
    }
}
