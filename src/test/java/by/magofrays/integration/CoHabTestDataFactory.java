package by.magofrays.integration;

import by.magofrays.dto.request.AttachRoleRequest;
import by.magofrays.dto.request.CreateInvitationRequest;
import by.magofrays.dto.request.CreateUpdateFamilyRequest;
import by.magofrays.dto.request.CreateUpdateRoleRequest;
import by.magofrays.dto.request.CreateUpdateTaskRequest;
import by.magofrays.dto.request.DeleteTaskRequest;
import by.magofrays.dto.request.DeleteRoleRequest;
import by.magofrays.dto.request.LoginRequest;
import by.magofrays.dto.request.MarkCheckTaskRequest;
import by.magofrays.dto.request.RefreshTokenRequest;
import by.magofrays.dto.request.TaskFilters;
import by.magofrays.dto.request.RegistrationRequest;
import by.magofrays.entity.Access;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class CoHabTestDataFactory {
    private static final String PASSWORD = "test-password";

    private CoHabTestDataFactory() {
    }

    public static RegistrationRequest registration(String username) {
        return new RegistrationRequest(username, PASSWORD, "Анна", "Тестова", LocalDate.of(1999, 1, 1));
    }

    public static LoginRequest login(String username) {
        return new LoginRequest(username, PASSWORD);
    }

    public static LoginRequest login(String username, String password) {
        return new LoginRequest(username, password);
    }

    public static RefreshTokenRequest refreshTokenRequest(String token) {
        return new RefreshTokenRequest(token);
    }

    public static RefreshTokenRequest unknownRefreshTokenRequest() {
        return refreshTokenRequest("A".repeat(43));
    }

    public static CreateUpdateFamilyRequest family(String familyName) {
        return new CreateUpdateFamilyRequest(null, familyName);
    }

    public static CreateUpdateFamilyRequest rename(UUID familyId, String familyName) {
        return new CreateUpdateFamilyRequest(familyId, familyName);
    }

    public static CreateInvitationRequest invitation(UUID familyId) {
        return new CreateInvitationRequest(familyId, 2, LocalDateTime.now().plusHours(1));
    }

    public static AttachRoleRequest assignRole(UUID familyId, UUID familyMemberId, String roleName) {
        return new AttachRoleRequest(familyId, familyMemberId, roleName);
    }

    public static CreateUpdateRoleRequest roleWithoutAccesses(UUID roleId, UUID familyId, String name) {
        return roleAccesses(roleId, familyId, name);
    }

    public static CreateUpdateRoleRequest roleAccesses(UUID roleId, UUID familyId, String name, Access... accesses) {
        return new CreateUpdateRoleRequest(roleId, familyId, name, 10, List.of(accesses));
    }

    public static CreateUpdateTaskRequest task(UUID familyId, String name) {
        return task(familyId, name, null);
    }

    public static CreateUpdateTaskRequest task(UUID familyId, String name, UUID assignee) {
        return new CreateUpdateTaskRequest(null, name, "Описание", familyId, assignee, LocalDateTime.now().plusDays(1));
    }

    public static CreateUpdateTaskRequest changeDeadline(UUID familyId, UUID taskId, LocalDateTime dueDate) {
        return new CreateUpdateTaskRequest(taskId, null, null, familyId, null, dueDate);
    }

    public static DeleteTaskRequest removeTask(UUID familyId, UUID taskId) {
        return new DeleteTaskRequest(taskId, familyId);
    }

    public static DeleteRoleRequest removeRole(UUID familyId, UUID roleId) {
        return new DeleteRoleRequest(familyId, roleId);
    }

    public static TaskFilters checkedTasksFor(UUID assignee, LocalDateTime dueTo) {
        return new TaskFilters(true, true, assignee, null, null, dueTo);
    }

    public static MarkCheckTaskRequest mark(UUID taskId) {
        return new MarkCheckTaskRequest(taskId, true, null);
    }

    public static MarkCheckTaskRequest check(UUID taskId) {
        return new MarkCheckTaskRequest(taskId, null, true);
    }
}
