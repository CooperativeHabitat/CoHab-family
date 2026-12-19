package by.magofrays.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static by.magofrays.integration.CoHabTestDataFactory.login;
import static by.magofrays.integration.GoogleOidcTestHelper.CLIENT_ID;
import static by.magofrays.security.GlobalAuthorities.VERIFIED_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

class AuthIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabApiTestHelper api;
    @Autowired
    private GoogleOidcTestHelper google;
    @Autowired
    private CoHabDatabaseTestHelper database;
    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void shouldUseConfiguredTokenLifetimesAndCurrentAuthoritiesWhenRegistering() {
        var before = Instant.now();
        var refreshTtl = Duration.ofDays(30);

        var registration = api.register("member");
        var accessToken = jwtDecoder.decode(registration.getToken());
        var refreshExpiry = database.refreshSessionExpiry(UUID.fromString(accessToken.getSubject()));

        assertThat(accessToken.getClaimAsStringList("scope")).containsExactly(VERIFIED_USER);
        assertThat(Duration.between(accessToken.getIssuedAt(), accessToken.getExpiresAt())).isEqualTo(Duration.ofHours(1));
        assertThat(refreshExpiry).isBetween(before.plus(refreshTtl), Instant.now().plus(refreshTtl));
    }

    @Test
    void shouldIssueUsableTokenWhenPasswordIsCorrect() {
        var registration = api.register("member");
        var request = login("member");

        var login = api.login(request);

        assertThat(login.getExpiresAt()).isNotBlank();
        assertThat(login.getRefreshToken()).isNotBlank();
        assertThat(api.me(login.getToken())).isEqualTo(api.me(registration.getToken()));
    }

    @Test
    void shouldRejectLoginWhenPasswordIsIncorrect() {
        api.register("member");
        var request = login("member", "wrong-password");

        var status = api.loginStatus(request);

        assertThat(status).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldRejectLoginWhenRequestIsAlreadyAuthenticated() {
        var token = api.register("member").getToken();
        var request = login("member");

        var status = api.loginStatus(token, request);

        assertThat(status).isEqualTo(FORBIDDEN);
        assertThat(api.isAuthenticated(token)).isEqualTo(OK);
    }

    @Test
    void shouldRequireUserAuthorityWhenCreatingFamily() {
        api.register("member");
        database.revokeVerifiedAuthority("member");
        var token = api.login(login("member")).getToken();

        var status = api.createFamilyStatus(token, "Новая семья");

        assertThat(api.isAuthenticated(token)).isEqualTo(OK);
        assertThat(api.isUser(token)).isEqualTo(FORBIDDEN);
        assertThat(status).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldReturnCoHabTokenWhenGoogleExchangesTheAuthorizationCode() throws Exception {
        var code = google.codeForSubject("google-member", CLIENT_ID);

        var login = api.googleLogin(code);

        assertThat(login.getExpiresAt()).isNotBlank();
        assertThat(login.getRefreshToken()).isNotBlank();
        assertThat(api.me(login.getToken()).personalInfo().email()).isEqualTo("google-test@example.com");
    }

    @Test
    void shouldUseTheSameAccountWhenGoogleExchangesTwoCodesForTheSameSubject() throws Exception {
        var firstCode = google.codeForSubject("google-member", CLIENT_ID);
        var secondCode = google.codeForSubject("google-member", CLIENT_ID);
        var firstLogin = api.googleLogin(firstCode);

        var secondLogin = api.googleLogin(secondCode);

        assertThat(api.me(secondLogin.getToken())).isEqualTo(api.me(firstLogin.getToken()));
        assertThat(api.me(secondLogin.getToken()).personalInfo().email()).isEqualTo("google-test@example.com");
    }

    @Test
    void shouldRejectGoogleTokenWhenItIsIssuedForAnotherClient() throws Exception {
        var code = google.codeForSubject("google-member", "other-client");

        var status = api.googleLoginStatus(code);

        assertThat(status).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldRejectLoginWhenGoogleRejectsTheAuthorizationCode() {
        var code = google.rejectedCode();

        var status = api.googleLoginStatus(code);

        assertThat(status).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldReturnBadGatewayWhenGoogleOmitsTheIdToken() {
        var code = google.codeWithoutIdToken();

        var status = api.googleLoginStatus(code);

        assertThat(status).isEqualTo(BAD_GATEWAY);
    }

    @Test
    void shouldReturnBadGatewayWhenGoogleIsUnavailable() {
        var code = google.codeDuringOutage();

        var status = api.googleLoginStatus(code);

        assertThat(status).isEqualTo(BAD_GATEWAY);
    }

    @Test
    void shouldRejectLoginBeforeExchangeWhenRequestHeaderIsMissing() throws Exception {
        var code = google.codeForSubject("google-member", CLIENT_ID);

        var status = api.googleLoginWithoutRequestHeader(code);

        assertThat(status).isEqualTo(BAD_REQUEST);
        google.verifyNotExchanged(code);
    }
}
