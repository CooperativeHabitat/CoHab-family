package by.magofrays.integration;

import by.magofrays.dto.request.AttachRoleRequest;
import by.magofrays.dto.request.CreateInvitationRequest;
import by.magofrays.dto.request.CreateUpdateFamilyRequest;
import by.magofrays.dto.request.CreateUpdateRoleRequest;
import by.magofrays.dto.request.CreateUpdateTaskRequest;
import by.magofrays.dto.request.DeleteTaskRequest;
import by.magofrays.dto.request.GoogleLoginRequest;
import by.magofrays.dto.request.InvitationRequest;
import by.magofrays.dto.request.LoginRequest;
import by.magofrays.dto.request.MarkCheckTaskRequest;
import by.magofrays.dto.request.RefreshTokenRequest;
import by.magofrays.dto.response.LoginResponse;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.dto.response.ReadTaskDto;
import by.magofrays.dto.response.RoleResponse;
import by.magofrays.entity.Invitation;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import static by.magofrays.integration.CoHabTestDataFactory.family;
import static by.magofrays.integration.CoHabTestDataFactory.refreshTokenRequest;
import static by.magofrays.integration.CoHabTestDataFactory.registration;
import static by.magofrays.integration.CoHabTestDataFactory.task;

final class CoHabApiTestHelper {
    private final RestTestClient client;

    CoHabApiTestHelper(RestTestClient client) {
        this.client = client;
    }

    LoginResponse register(String username) {
        return client.post().uri("/api/auth/registration").body(registration(username)).exchange()
                .expectStatus().isCreated().expectBody(LoginResponse.class).returnResult().getResponseBody();
    }

    LoginResponse login(LoginRequest request) {
        return client.post().uri("/api/auth/login").body(request).exchange()
                .expectStatus().isOk().expectBody(LoginResponse.class).returnResult().getResponseBody();
    }

    HttpStatusCode loginStatus(LoginRequest request) {
        return loginStatus(null, request);
    }

    HttpStatusCode loginStatus(String token, LoginRequest request) {
        return status(authorize(client.post().uri("/api/auth/login"), token).body(request).exchange());
    }

    HttpStatusCode isAuthenticated(String token) {
        return status(authorize(client.post().uri("/api/auth/isAuthenticated"), token).exchange());
    }

    HttpStatusCode isUser(String token) {
        return status(authorize(client.post().uri("/api/auth/isUser"), token).exchange());
    }

    LoginResponse refreshTokens(String refreshToken) {
        return refreshRequest(refreshTokenRequest(refreshToken))
                .expectStatus().isOk().expectHeader().valueEquals(HttpHeaders.CACHE_CONTROL, "no-store")
                .expectBody(LoginResponse.class).returnResult().getResponseBody();
    }

    HttpStatusCode refreshStatus(RefreshTokenRequest request) {
        return status(refreshRequest(request));
    }

    List<HttpStatusCode> concurrentRefreshStatuses(RefreshTokenRequest request) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = CompletableFuture.supplyAsync(() -> refreshStatus(request), executor);
            var second = CompletableFuture.supplyAsync(() -> refreshStatus(request), executor);
            return List.of(first.join(), second.join());
        }
    }

    private RestTestClient.ResponseSpec refreshRequest(RefreshTokenRequest request) {
        return client.post().uri("/api/auth/refresh").body(request).exchange();
    }

    LoginResponse googleLogin(String code) {
        return googleLoginRequest(code)
                .expectStatus().isOk().expectBody(LoginResponse.class).returnResult().getResponseBody();
    }

    HttpStatusCode googleLoginStatus(String code) {
        return status(googleLoginRequest(code));
    }

    HttpStatusCode googleLoginWithoutRequestHeader(String code) {
        return status(client.post().uri("/api/auth/google").body(new GoogleLoginRequest(code)).exchange());
    }

    private RestTestClient.ResponseSpec googleLoginRequest(String code) {
        return client.post().uri("/api/auth/google").header("X-Requested-With", "XMLHttpRequest")
                .body(new GoogleLoginRequest(code)).exchange();
    }

    ReadMemberDto me(String token) {
        return authorize(client.get().uri("/api/member/"), token).exchange().expectStatus().isOk()
                .expectBody(ReadMemberDto.class).returnResult().getResponseBody();
    }

    List<ReadFamilyMemberDto> families(String token) {
        return authorize(client.get().uri("/api/member/families"), token).exchange().expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<ReadFamilyMemberDto>>() {})
                .returnResult().getResponseBody();
    }

    ReadFamilyMemberDto createFamily(String token, String name) {
        return authorize(client.post().uri("/api/family/create"), token).body(family(name)).exchange()
                .expectStatus().isCreated().expectBody(ReadFamilyMemberDto.class).returnResult().getResponseBody();
    }

    HttpStatusCode createFamilyStatus(String token, String name) {
        return status(authorize(client.post().uri("/api/family/create"), token).body(family(name)).exchange());
    }

    HttpStatusCode renameFamily(String token, CreateUpdateFamilyRequest request) {
        return status(authorize(client.put().uri("/api/family"), token).body(request).exchange());
    }

    Invitation invite(String token, CreateInvitationRequest request) {
        return authorize(client.post().uri("/api/family/create-invitation"), token).body(request).exchange()
                .expectStatus().isCreated().expectBody(Invitation.class).returnResult().getResponseBody();
    }

    ReadFamilyMemberDto join(String token, Invitation invitation) {
        return joinRequest(token, invitation).expectStatus().isOk()
                .expectBody(ReadFamilyMemberDto.class).returnResult().getResponseBody();
    }

    HttpStatusCode joinStatus(String token, Invitation invitation) {
        return status(joinRequest(token, invitation));
    }

    HttpStatusCode deleteFamily(String token, UUID familyId) {
        return status(authorize(client.delete().uri("/api/family/{familyId}", familyId), token).exchange());
    }

    HttpStatusCode familyAccessStatus(String token, UUID familyId) {
        return status(authorize(client.get().uri("/api/family/{familyId}/accesses", familyId), token).exchange());
    }

    ReadTaskDto createTask(String token, UUID familyId, String name) {
        return authorize(client.post().uri("/api/task/create"), token).body(task(familyId, name)).exchange()
                .expectStatus().isCreated().expectBody(ReadTaskDto.class).returnResult().getResponseBody();
    }

    HttpStatusCode createTaskStatus(String token, CreateUpdateTaskRequest request) {
        return status(authorize(client.post().uri("/api/task/create"), token).body(request).exchange());
    }

    HttpStatusCode updateTask(String token, CreateUpdateTaskRequest request) {
        return status(authorize(client.put().uri("/api/task/update"), token).body(request).exchange());
    }

    HttpStatusCode deleteTask(String token, DeleteTaskRequest request) {
        return status(authorize(client.method(HttpMethod.DELETE).uri("/api/task"), token)
                .body(request).exchange());
    }

    void setTaskProgress(String token, MarkCheckTaskRequest request) {
        authorize(client.post().uri("/api/task/mark-check"), token).body(request).exchange().expectStatus().isOk();
    }

    List<ReadTaskDto> activeTasks(String token, UUID familyId) {
        return activeTasksRequest(token, familyId.toString()).expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<ReadTaskDto>>() {})
                .returnResult().getResponseBody();
    }

    HttpStatusCode activeTasksStatus(String token, String familyId) {
        return status(activeTasksRequest(token, familyId));
    }

    RoleResponse role(String token, UUID familyId, String name) {
        var roles = authorize(client.get().uri("/api/role/{familyId}", familyId), token).exchange().expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<RoleResponse>>() {})
                .returnResult().getResponseBody();
        return roles.stream().filter(role -> role.getName().equals(name)).findFirst().orElseThrow();
    }

    void attachRole(String token, AttachRoleRequest request) {
        authorize(client.post().uri("/api/role/attach"), token).body(request).exchange().expectStatus().isOk();
    }

    void updateRole(String token, CreateUpdateRoleRequest request) {
        authorize(client.put().uri("/api/role"), token).body(request).exchange().expectStatus().isOk();
    }

    HttpStatusCode updateRoleStatus(String token, CreateUpdateRoleRequest request) {
        return status(authorize(client.put().uri("/api/role"), token).body(request).exchange());
    }

    JsonNode openApi() {
        return client.get().uri("/v3/api-docs").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    String swaggerUi() {
        return client.get().uri("/swagger-ui/index.html").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
    }

    private RestTestClient.ResponseSpec joinRequest(String token, Invitation invitation) {
        return authorize(client.post().uri("/api/family/use-invitation"), token)
                .body(new InvitationRequest(invitation.getInvitationCode())).exchange();
    }

    private RestTestClient.ResponseSpec activeTasksRequest(String token, String familyId) {
        return authorize(client.get().uri("/api/task/{familyId}/active", familyId), token).exchange();
    }

    private <T extends RestTestClient.RequestHeadersSpec<?>> T authorize(T request, String token) {
        request.headers(headers -> {
            if (token != null) {
                headers.setBearerAuth(token);
            }
        });
        return request;
    }

    private HttpStatusCode status(RestTestClient.ResponseSpec spec) {
        return spec.returnResult(Void.class).getStatus();
    }
}
