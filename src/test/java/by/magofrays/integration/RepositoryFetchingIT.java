package by.magofrays.integration;

import by.magofrays.dto.response.ReadTaskDto;
import by.magofrays.dto.response.RoleResponse;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.mapper.TaskMapper;
import by.magofrays.repository.FamilyMemberRepository;
import by.magofrays.repository.MemberRepository;
import by.magofrays.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static by.magofrays.integration.CoHabTestDataFactory.invitation;
import static by.magofrays.integration.CoHabTestDataFactory.task;
import static org.assertj.core.api.Assertions.assertThat;

class RepositoryFetchingIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabApiTestHelper api;
    @Autowired
    private CoHabDatabaseTestHelper database;
    @Autowired
    private MemberRepository members;
    @Autowired
    private MemberMapper memberMapper;
    @Autowired
    private FamilyMemberRepository memberships;
    @Autowired
    private TaskRepository tasks;
    @Autowired
    private TaskMapper taskMapper;

    @Test
    void shouldFetchAllMembershipsAndCountsInTwoQueries() {
        var member = api.register("member").getToken();
        var firstOwner = api.register("first-owner").getToken();
        var secondOwner = api.register("second-owner").getToken();
        var firstFamily = api.createFamily(firstOwner, "Первая семья").getFamily().id();
        var secondFamily = api.createFamily(secondOwner, "Вторая семья").getFamily().id();
        api.join(member, api.invite(firstOwner, invitation(firstFamily)));
        api.join(member, api.invite(secondOwner, invitation(secondFamily)));

        var measured = database.measureQueries(() -> api.families(member));

        assertThat(measured.result()).hasSize(2).allSatisfy(membership -> {
            assertThat(membership.getFamily().memberCount()).isEqualTo(2);
            assertThat(membership.getRoles()).singleElement().satisfies(role ->
                    assertThat(role.getMemberCount()).isEqualTo(2));
        });
        assertThat(measured.statements()).isEqualTo(2);
    }

    @Test
    void shouldFetchFamilyMembersWithProfilesAndRolesInThreeQueries() {
        var owner = api.register("owner").getToken();
        var first = api.register("first").getToken();
        var second = api.register("second").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var code = api.invite(owner, invitation(familyId));
        api.join(first, code);
        api.join(second, code);

        var measured = database.measureQueries(() -> api.familyMembers(owner, familyId));

        assertThat(measured.result()).hasSize(3).allSatisfy(membership -> {
            assertThat(membership.getMember().personalInfo()).isNotNull();
            assertThat(membership.getFamily().memberCount()).isEqualTo(3);
        });
        assertThat(measured.statements()).isEqualTo(3);
    }

    @Test
    void shouldFetchFamilyTasksWithParticipantProfilesInThreeQueries() {
        var owner = api.register("owner").getToken();
        var first = api.register("first").getToken();
        var second = api.register("second").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var code = api.invite(owner, invitation(familyId));
        api.join(first, code);
        api.join(second, code);
        api.createTask(owner, familyId, "Первая задача");
        api.createTask(first, familyId, "Вторая задача");
        api.createTask(second, familyId, "Третья задача");

        var measured = database.measureQueries(() -> api.activeTasks(owner, familyId));

        assertThat(measured.result()).hasSize(3)
                .extracting(task -> task.createdBy().getUsername())
                .containsExactlyInAnyOrder("owner", "first", "second");
        assertThat(measured.result()).allSatisfy(task -> assertThat(task.issuedTo().getPersonalInfo()).isNotNull());
        assertThat(measured.statements()).isEqualTo(3);
    }

    @Test
    void shouldFetchAssignedTasksInOneQuery() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var first = api.createTask(owner, familyId, "Первая задача");
        var second = api.createTask(owner, familyId, "Вторая задача");

        var measured = database.measureQueries(() -> api.assignedTasks(owner));

        assertThat(measured.result()).extracting(ReadTaskDto::id).containsExactlyInAnyOrder(first.id(), second.id());
        assertThat(measured.statements()).isOne();
    }

    @Test
    void shouldFetchFamilyRolesAndTheirMemberCountsInThreeQueries() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));

        var measured = database.measureQueries(() -> api.roles(owner, familyId));

        assertThat(measured.result()).extracting(RoleResponse::getMemberCount).containsExactlyInAnyOrder(1, 2);
        assertThat(measured.statements()).isEqualTo(3);
    }

    @Test
    void shouldMapDetachedMembershipWithProfileAndCountsWithoutQueries() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var family = api.createFamily(owner, "Семья").getFamily().id();
        var expected = api.join(member, api.invite(owner, invitation(family)));
        var membership = memberships.findMembershipDetails(expected.getId()).orElseThrow();

        var measured = database.measureQueries(() -> memberMapper.toMembershipDto(membership));

        assertThat(measured.result()).isEqualTo(expected);
        assertThat(measured.result().getRoles()).singleElement().extracting(RoleResponse::getMemberCount).isEqualTo(2);
        assertThat(measured.statements()).isZero();
    }

    @Test
    void shouldMapDetachedMemberWithProfileAndAuthoritiesWithoutQueries() {
        var token = api.register("member").getToken();
        var expected = api.me(token);
        var member = members.findProfileWithAuthorities(expected.id()).orElseThrow();

        var measured = database.measureQueries(() -> memberMapper.toDto(member));

        assertThat(measured.result()).isEqualTo(expected);
        assertThat(measured.statements()).isZero();
    }

    @Test
    void shouldMapDetachedTaskWithBothParticipantProfilesWithoutQueries() {
        var owner = api.register("owner").getToken();
        var assignee = api.register("assignee").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var membership = api.join(assignee, api.invite(owner, invitation(familyId)));
        var expected = api.createTask(owner, task(familyId, "Задача для участника", membership.getId()));
        var savedTask = tasks.findWithParticipants(expected.id()).orElseThrow();

        var measured = database.measureQueries(() -> taskMapper.toDto(savedTask));

        assertThat(measured.result()).isEqualTo(expected);
        assertThat(measured.statements()).isZero();
    }
}
