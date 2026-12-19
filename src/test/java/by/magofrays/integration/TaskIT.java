package by.magofrays.integration;

import by.magofrays.dto.response.ReadTaskDto;
import by.magofrays.entity.Access;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.stream.Stream;

import static by.magofrays.integration.CoHabTestDataFactory.changeDeadline;
import static by.magofrays.integration.CoHabTestDataFactory.check;
import static by.magofrays.integration.CoHabTestDataFactory.checkedTasksFor;
import static by.magofrays.integration.CoHabTestDataFactory.invitation;
import static by.magofrays.integration.CoHabTestDataFactory.mark;
import static by.magofrays.integration.CoHabTestDataFactory.removeTask;
import static by.magofrays.integration.CoHabTestDataFactory.roleAccesses;
import static by.magofrays.integration.CoHabTestDataFactory.roleWithoutAccesses;
import static by.magofrays.integration.CoHabTestDataFactory.task;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.*;

class TaskIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabApiTestHelper api;
    @Autowired
    private CoHabDatabaseTestHelper database;

    @Test
    void shouldReturnOnlyUncheckedFamilyTasksWhenDeadlinesDiffer() {
        var owner = api.register("owner").getToken();
        var firstFamily = api.createFamily(owner, "Эта семья").getFamily().id();
        var secondFamily = api.createFamily(owner, "Другая семья").getFamily().id();
        var later = api.createTask(owner, firstFamily, "Позже");
        var earlier = api.createTask(owner, firstFamily, "Раньше");
        var checked = api.createTask(owner, firstFamily, "Проверена");
        api.createTask(owner, secondFamily, "Чужая задача");
        var morning = LocalDateTime.of(2020, 1, 1, 8, 0);
        database.setTaskState(earlier.id(), morning, false, null);
        database.setTaskState(later.id(), morning.plusHours(2), true, false);
        database.setTaskState(checked.id(), morning.minusHours(1), true, true);

        var tasks = api.activeTasks(owner, firstFamily);

        assertThat(tasks).extracting(ReadTaskDto::id).containsExactly(earlier.id(), later.id());
    }

    @Test
    void shouldApplyStableOrderWhenDeadlinesAreEqual() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Одинаковые дедлайны").getFamily().id();
        var first = api.createTask(owner, familyId, "Первая задача");
        var second = api.createTask(owner, familyId, "Вторая задача");
        var deadline = LocalDateTime.of(2020, 1, 1, 8, 0);
        database.setTaskState(first.id(), deadline, false, false);
        database.setTaskState(second.id(), deadline, false, false);
        var expected = Stream.of(first.id(), second.id()).map(UUID::toString).sorted().toList();

        var tasks = api.activeTasks(owner, familyId);

        assertThat(tasks).extracting(task -> task.id().toString()).containsExactlyElementsOf(expected);
    }

    @Test
    void shouldReturnEmptyListWhenTheOnlyTaskIsChecked() {
        var token = api.register("owner").getToken();
        var familyId = api.createFamily(token, "Готовые задачи").getFamily().id();
        var task = api.createTask(token, familyId, "Проверяемая задача");
        api.setTaskProgress(token, mark(task.id()));
        api.setTaskProgress(token, check(task.id()));

        var tasks = api.activeTasks(token, familyId);

        assertThat(tasks).isEmpty();
    }

    @Test
    void shouldRejectReadWhenMemberLosesShowTasksPermission() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var role = api.role(owner, familyId, "Участник");
        assertThat(api.activeTasks(member, familyId)).isEmpty();
        api.updateRole(owner, roleWithoutAccesses(role.getId(), familyId, role.getName()));

        var status = api.activeTasksStatus(member, familyId.toString());

        assertThat(status).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldRejectReadWhenUserBelongsToAnotherFamily() {
        var owner = api.register("owner").getToken();
        var outsider = api.register("outsider").getToken();
        var familyId = api.createFamily(owner, "Защищённые задачи").getFamily().id();
        api.createFamily(outsider, "Другая семья");

        var status = api.activeTasksStatus(outsider, familyId.toString());

        assertThat(status).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldReturnNotFoundWhenRequestedFamilyDoesNotExist() {
        var token = api.register("owner").getToken();
        var missing = UUID.randomUUID();

        var status = api.activeTasksStatus(token, missing.toString());

        assertThat(status).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldReturnBadRequestWhenFamilyIdIsMalformed() {
        var token = api.register("owner").getToken();
        var invalidId = "not-a-uuid";

        var status = api.activeTasksStatus(token, invalidId);

        assertThat(status).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldRequireAuthenticationWhenListingActiveTasks() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();

        var status = api.activeTasksStatus(null, familyId.toString());

        assertThat(status).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldRejectUpdateWhenTaskBelongsToAnotherFamily() {
        var owner = api.register("owner").getToken();
        var firstFamily = api.createFamily(owner, "Эта семья").getFamily().id();
        var secondFamily = api.createFamily(owner, "Другая семья").getFamily().id();
        var task = api.createTask(owner, secondFamily, "Другая задача");
        var update = changeDeadline(firstFamily, task.id(), LocalDateTime.now().plusDays(2));

        var status = api.updateTask(owner, update);

        assertThat(status).isEqualTo(NOT_FOUND);
        assertThat(api.activeTasks(owner, secondFamily)).containsExactly(task);
    }

    @Test
    void shouldReorderActiveTasksWhenDeadlineChanges() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var moved = api.createTask(owner, familyId, "Переносимая задача");
        var retained = api.createTask(owner, familyId, "Задача с прежним сроком");
        var deadline = LocalDateTime.now().plusDays(3);

        var status = api.updateTask(owner, changeDeadline(familyId, moved.id(), deadline));

        assertThat(status).isEqualTo(OK);
        assertThat(api.activeTasks(owner, familyId)).extracting(ReadTaskDto::id)
                .containsExactly(retained.id(), moved.id());
    }

    @Test
    void shouldRejectUpdateWhenDeadlineIsInThePast() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var task = api.createTask(owner, familyId, "Задача с дедлайном");
        var deadline = LocalDateTime.now().minusDays(1);

        var status = api.updateTask(owner, changeDeadline(familyId, task.id(), deadline));

        assertThat(status).isEqualTo(BAD_REQUEST);
        assertThat(api.activeTasks(owner, familyId)).containsExactly(task);
    }

    @Test
    void shouldRejectCreationWhenMemberLacksCreateTaskPermission() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var role = api.role(owner, familyId, "Участник");
        api.updateRole(owner, roleWithoutAccesses(role.getId(), familyId, role.getName()));
        var request = task(familyId, "Новая задача");

        var status = api.createTaskStatus(member, request);

        assertThat(status).isEqualTo(FORBIDDEN);
        assertThat(api.activeTasks(owner, familyId)).isEmpty();
    }

    @Test
    void shouldRejectCreationForAnAssigneeWhenMemberLacksAssignTaskPermission() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var ownerMembership = api.createFamily(owner, "Семья");
        var familyId = ownerMembership.getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var role = api.role(owner, familyId, "Участник");
        api.updateRole(owner, roleAccesses(role.getId(), familyId, role.getName(), Access.CREATE_TASK));
        var request = task(familyId, "Задача для владельца", ownerMembership.getId());

        var status = api.createTaskStatus(member, request);

        assertThat(status).isEqualTo(FORBIDDEN);
        assertThat(api.activeTasks(owner, familyId)).isEmpty();
    }

    @Test
    void shouldAllowUpdateWhenMemberCreatedTheTask() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var task = api.createTask(member, familyId, "Задача участника");
        var deadline = LocalDateTime.now().plusDays(3);

        var status = api.updateTask(member, changeDeadline(familyId, task.id(), deadline));

        assertThat(status).isEqualTo(OK);
        assertThat(api.activeTasks(owner, familyId)).extracting(ReadTaskDto::dueDate)
                .containsExactly(deadline.toLocalDate());
    }

    @Test
    void shouldRejectDeletionWhenMemberLacksDeleteTaskPermissionAndIsNotAuthor() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var task = api.createTask(owner, familyId, "Задача владельца");

        var status = api.deleteTask(member, removeTask(familyId, task.id()));

        assertThat(status).isEqualTo(FORBIDDEN);
        assertThat(database.taskExists(task.id())).isTrue();
    }

    @Test
    void shouldCombineStatusAssigneeAndDeadlineWhenTasksAreFiltered() {
        var owner = api.register("owner").getToken();
        var membership = api.createFamily(owner, "Семья");
        var familyId = membership.getFamily().id();
        var matching = api.createTask(owner, familyId, "Проверена до дедлайна");
        var later = api.createTask(owner, familyId, "Проверена после дедлайна");
        api.createTask(owner, familyId, "Ещё в работе");
        var deadline = LocalDateTime.now().withNano(0);
        database.setTaskState(matching.id(), deadline, true, true);
        database.setTaskState(later.id(), deadline.plusHours(1), true, true);
        var filters = checkedTasksFor(membership.getId(), deadline);

        var tasks = api.filteredTasks(owner, familyId, filters);

        assertThat(tasks).extracting(ReadTaskDto::id).containsExactly(matching.id());
    }
}
