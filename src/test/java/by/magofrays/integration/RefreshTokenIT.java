package by.magofrays.integration;

import by.magofrays.entity.SuperRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static by.magofrays.integration.CoHabTestDataFactory.login;
import static by.magofrays.integration.CoHabTestDataFactory.refreshTokenRequest;
import static by.magofrays.integration.CoHabTestDataFactory.unknownRefreshTokenRequest;
import static by.magofrays.integration.GoogleOidcTestHelper.CLIENT_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

class RefreshTokenIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabApiTestHelper api;
    @Autowired
    private CoHabDatabaseTestHelper database;
    @Autowired
    private GoogleOidcTestHelper google;

    @Test
    void shouldRotateTokensWhenRefreshingPasswordLogin() {
        api.register("member");
        var login = api.login(login("member"));
        var member = api.me(login.getToken());
        var previousRefresh = refreshTokenRequest(login.getRefreshToken());

        var refreshed = api.refreshTokens(login.getRefreshToken());

        assertThat(refreshed.getToken()).isNotEqualTo(login.getToken());
        assertThat(refreshed.getRefreshToken()).isNotBlank().isNotEqualTo(login.getRefreshToken());
        assertThat(api.me(refreshed.getToken())).isEqualTo(member);
        assertThat(api.refreshStatus(previousRefresh)).isEqualTo(UNAUTHORIZED);
        assertThat(api.me(api.refreshTokens(refreshed.getRefreshToken()).getToken())).isEqualTo(member);
    }

    @Test
    void shouldIssueNewAccessTokenWithoutGoogleWhenRefreshingGoogleLogin() throws Exception {
        var code = google.codeForSubject("google-member", CLIENT_ID);
        var login = api.googleLogin(code);
        var member = api.me(login.getToken());

        var refreshed = api.refreshTokens(login.getRefreshToken());

        assertThat(refreshed.getToken()).isNotEqualTo(login.getToken());
        assertThat(api.me(refreshed.getToken())).isEqualTo(member);
        google.verifyExchangeCount(code, 1);
    }

    @Test
    void shouldRejectRefreshWhenSessionHasExpired() {
        var login = api.register("member");
        var memberId = api.me(login.getToken()).id();
        database.expireRefreshSessions(memberId);
        var request = refreshTokenRequest(login.getRefreshToken());

        var status = api.refreshStatus(request);

        assertThat(status).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldRejectRefreshWhenTokenIsUnknown() {
        var login = api.register("member");
        var request = unknownRefreshTokenRequest();

        var status = api.refreshStatus(request);

        assertThat(status).isEqualTo(UNAUTHORIZED);
        assertThat(api.refreshTokens(login.getRefreshToken()).getToken()).isNotBlank();
    }

    @Test
    void shouldRejectRefreshWhenTokenIsMissing() {
        var login = api.register("member");
        var request = refreshTokenRequest(null);

        var status = api.refreshStatus(request);

        assertThat(status).isEqualTo(BAD_REQUEST);
        assertThat(api.refreshTokens(login.getRefreshToken()).getToken()).isNotBlank();
    }

    @Test
    void shouldRejectExchangeWhenAccessTokenIsSentAsRefreshToken() {
        var login = api.register("member");
        var request = refreshTokenRequest(login.getToken());

        var status = api.refreshStatus(request);

        assertThat(status).isEqualTo(UNAUTHORIZED);
        assertThat(api.isAuthenticated(login.getToken())).isEqualTo(OK);
    }

    @Test
    void shouldRejectRefreshTokenWhenUsedAsAnAccessToken() {
        var login = api.register("member");
        var refresh = login.getRefreshToken();

        var status = api.isAuthenticated(refresh);

        assertThat(status).isEqualTo(UNAUTHORIZED);
        assertThat(api.isAuthenticated(login.getToken())).isEqualTo(OK);
    }

    @Test
    void shouldAllowOnlyOneRefreshWhenTheSameTokenIsSentConcurrently() {
        var login = api.register("member");
        var request = refreshTokenRequest(login.getRefreshToken());

        var results = api.concurrentRefreshStatuses(request);

        assertThat(results).containsExactlyInAnyOrder(OK, UNAUTHORIZED);
        assertThat(api.refreshStatus(request)).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldUseCurrentMemberAuthoritiesWhenRefreshing() {
        var login = api.register("member");
        database.setSuperRole("member", SuperRole.BAD_USER);

        var refreshed = api.refreshTokens(login.getRefreshToken());

        assertThat(api.isAuthenticated(refreshed.getToken())).isEqualTo(OK);
        assertThat(api.isUser(refreshed.getToken())).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldStoreOnlyTokenHashWhenCreatingSession() {
        var login = api.register("member");
        var member = api.me(login.getToken());

        var storedHashes = database.refreshTokenHashes(member.id());

        assertThat(storedHashes).singleElement().asString().matches("[a-f0-9]{64}");
        assertThat(storedHashes).doesNotContain(login.getRefreshToken());
    }
}
