package by.magofrays.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabApiTestHelper api;

    @Test
    void shouldDescribeNewOperationsAndBearerAuthenticationWhenOpenApiIsRequested() {
        var activePath = "/paths/~1api~1v1~1task~1{familyId}~1active/get";
        var deletePath = "/paths/~1api~1v1~1family~1{familyId}/delete";

        var spec = api.openApi();

        assertThat(spec.at(activePath + "/responses/200/content/*~1*/schema/items/$ref").asString())
                .isEqualTo("#/components/schemas/ReadTaskDto");
        assertThat(spec.at(deletePath + "/responses/204").isObject()).isTrue();
        assertThat(spec.at("/components/securitySchemes/bearerAuth/scheme").asString()).isEqualTo("bearer");
        assertThat(spec.at("/paths/~1api~1v1~1auth~1login/post/security").isArray()).isTrue();
        assertThat(spec.at("/paths/~1api~1v1~1auth~1login/post/security").size()).isZero();
    }

    @Test
    void shouldServeSwaggerUiWhenRequestedAnonymously() {
        var title = "Swagger UI";

        var page = api.swaggerUi();

        assertThat(page).contains(title);
        assertThat(page).contains("swagger-initializer.js");
    }

    @Test
    void shouldDescribeTheAuthorizationCodeWhenGoogleLoginIsDocumented() {
        var requestSchema = "/components/schemas/GoogleLoginRequest";
        var googleLogin = "/paths/~1api~1v1~1auth~1google/post";

        var spec = api.openApi();

        assertThat(spec.at(requestSchema + "/properties/code/type").asString()).isEqualTo("string");
        assertThat(spec.at(requestSchema + "/required").toString()).contains("\"code\"");
        assertThat(spec.at(googleLogin + "/responses/200").isObject()).isTrue();
    }

    @Test
    void shouldDescribeHowToRefreshWithoutBearerAuthentication() {
        var refreshPath = "/paths/~1api~1v1~1auth~1refresh/post";
        var requestProperty = "/components/schemas/RefreshTokenRequest/properties/refreshToken";

        var spec = api.openApi();

        assertThat(spec.at(refreshPath + "/security").isArray()).isTrue();
        assertThat(spec.at(refreshPath + "/security").size()).isZero();
        assertThat(spec.at(requestProperty + "/type").asString()).isEqualTo("string");
    }
}
