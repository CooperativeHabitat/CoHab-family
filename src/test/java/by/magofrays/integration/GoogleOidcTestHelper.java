package by.magofrays.integration;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

final class GoogleOidcTestHelper implements AutoCloseable {
    static final String CLIENT_ID = "cohab-integration-test";
    static final String CLIENT_SECRET = "test-client-secret";
    static final String REDIRECT_URI = "https://frontend.example.test";

    private final WireMockServer server = new WireMockServer(options().dynamicPort());
    private final RSAKey key;

    GoogleOidcTestHelper() {
        try {
            key = new RSAKeyGenerator(2048).keyID("integration-test").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        server.start();
        server.stubFor(get("/.well-known/openid-configuration").willReturn(okJson("""
                {"issuer":"%s","jwks_uri":"%s/keys","id_token_signing_alg_values_supported":["RS256"]}
                """.formatted(issuer(), issuer()))));
        server.stubFor(get("/keys").willReturn(okJson(new JWKSet(key.toPublicJWK()).toString())));
    }

    String issuer() {
        return server.baseUrl();
    }

    String tokenUri() {
        return issuer() + "/token";
    }

    String codeForSubject(String subject, String audience) throws JOSEException {
        var code = newCode();
        server.stubFor(exchangeRequest(code).willReturn(okJson("""
                {"id_token":"%s","access_token":"google-access-token","refresh_token":"google-refresh-token"}
                """.formatted(idToken(subject, audience)))));
        return code;
    }

    String rejectedCode() {
        var code = newCode();
        server.stubFor(exchangeRequest(code).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json").withBody("{\"error\":\"invalid_grant\"}")));
        return code;
    }

    String codeWithoutIdToken() {
        var code = newCode();
        server.stubFor(exchangeRequest(code).willReturn(okJson("{\"access_token\":\"google-access-token\"}")));
        return code;
    }

    String codeDuringOutage() {
        var code = newCode();
        server.stubFor(exchangeRequest(code).willReturn(aResponse().withStatus(503)));
        return code;
    }

    void verifyNotExchanged(String code) {
        verifyExchangeCount(code, 0);
    }

    void verifyExchangeCount(String code, int count) {
        server.verify(count, postRequestedFor(urlEqualTo("/token")).withFormParam("code", equalTo(code)));
    }

    private String newCode() {
        return "4/" + UUID.randomUUID() + "+";
    }

    private MappingBuilder exchangeRequest(String code) {
        return post("/token")
                .withHeader("Content-Type", containing("application/x-www-form-urlencoded"))
                .withFormParam("code", equalTo(code))
                .withFormParam("grant_type", equalTo("authorization_code"))
                .withFormParam("client_id", equalTo(CLIENT_ID))
                .withFormParam("client_secret", equalTo(CLIENT_SECRET))
                .withFormParam("redirect_uri", equalTo(REDIRECT_URI));
    }

    private String idToken(String subject, String audience) throws JOSEException {
        var claims = new JWTClaimsSet.Builder().issuer(issuer())
                .subject(subject)
                .audience(audience)
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(Instant.now().plusSeconds(120)))
                .claim("email", "google-test@example.com")
                .claim("email_verified", true)
                .claim("given_name", "Анна")
                .claim("family_name", "Тестова")
                .build();
        var header = new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).keyID(key.getKeyID()).build();
        var token = new SignedJWT(header, claims);
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }

    @Override
    public void close() {
        server.stop();
    }
}
