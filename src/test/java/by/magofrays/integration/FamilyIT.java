package by.magofrays.integration;

import by.magofrays.dto.response.RoleResponse;
import by.magofrays.service.InvitationCleanupService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static by.magofrays.integration.CoHabTestDataFactory.assignRole;
import static by.magofrays.integration.CoHabTestDataFactory.invitation;
import static by.magofrays.integration.CoHabTestDataFactory.removeRole;
import static by.magofrays.integration.CoHabTestDataFactory.rename;
import static by.magofrays.integration.CoHabTestDataFactory.roleWithoutAccesses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.*;

class FamilyIT extends AbstractIntegrationTest {
    @Autowired
    private CoHabApiTestHelper api;
    @Autowired
    private CoHabDatabaseTestHelper database;
    @Autowired
    private InvitationCleanupService invitationCleanup;

    @Test
    void shouldDeleteDependentRowsWhenOwnerDeletesFamily() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var removed = api.createFamily(owner, "Семья для удаления").getFamily().id();
        var retained = api.createFamily(owner, "Другая семья").getFamily().id();
        var taskToDelete = api.createTask(owner, removed, "Удаляемая задача");
        var retainedTask = api.createTask(owner, retained, "Другая задача");
        var code = api.invite(owner, invitation(removed));
        api.join(member, code);
        assertThat(api.familyAccessStatus(member, removed)).isEqualTo(OK);

        var status = api.deleteFamily(owner, removed);

        assertThat(status).isEqualTo(NO_CONTENT);
        assertThat(database.familyRows(removed)).isEqualTo(new CoHabDatabaseTestHelper.FamilyRows(0, 0, 0, 0));
        assertThat(database.taskExists(taskToDelete.id())).isFalse();
        assertThat(database.taskExists(retainedTask.id())).isTrue();
        assertThat(api.families(member)).isEmpty();
        assertThat(api.joinStatus(member, code)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldRejectDeletionWhenAdministratorDoesNotOwnFamily() {
        var owner = api.register("owner").getToken();
        var admin = api.register("admin").getToken();
        var familyId = api.createFamily(owner, "Семья владельца").getFamily().id();
        var adminId = api.join(admin, api.invite(owner, invitation(familyId))).getId();
        api.attachRole(owner, assignRole(familyId, adminId, "Админ"));

        var status = api.deleteFamily(admin, familyId);

        assertThat(status).isEqualTo(FORBIDDEN);
        assertThat(database.familyRows(familyId).memberships()).isEqualTo(2);
    }

    @Test
    void shouldRejectDeletionWhenFamilyDoesNotExist() {
        var token = api.register("owner").getToken();
        var missing = UUID.randomUUID();

        var status = api.deleteFamily(token, missing);

        assertThat(status).isEqualTo(NOT_FOUND);
        assertThat(api.families(token)).isEmpty();
    }

    @Test
    void shouldRequireAuthenticationWhenDeletingFamily() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Защищённая семья").getFamily().id();

        var status = api.deleteFamily(null, familyId);

        assertThat(status).isEqualTo(UNAUTHORIZED);
        assertThat(database.familyRows(familyId).families()).isOne();
    }

    @Test
    void shouldPersistNewNameWhenOwnerRenamesFamily() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Старое название").getFamily().id();

        var status = api.renameFamily(owner, rename(familyId, "Новое название"));

        assertThat(status).isEqualTo(OK);
        assertThat(api.families(owner)).singleElement().satisfies(
                membership -> assertThat(membership.getFamily().familyName()).isEqualTo("Новое название"));
    }

    @Test
    void shouldRejectRenameWhenNameIsBlank() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Текущее название").getFamily().id();

        var status = api.renameFamily(owner, rename(familyId, " "));

        assertThat(status).isEqualTo(BAD_REQUEST);
        assertThat(api.families(owner)).singleElement().satisfies(
                membership -> assertThat(membership.getFamily().familyName()).isEqualTo("Текущее название"));
    }

    @Test
    void shouldRejectRoleUpdateWhenMemberLacksManageRolePermission() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var role = api.role(owner, familyId, "Участник");
        var request = roleWithoutAccesses(role.getId(), familyId, role.getName());

        var status = api.updateRoleStatus(member, request);

        assertThat(status).isEqualTo(FORBIDDEN);
        assertThat(api.role(owner, familyId, role.getName()).getAccessList()).isEqualTo(role.getAccessList());
    }

    @Test
    void shouldRemoveMembershipAndCachedRightsWhenMemberLeavesFamily() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var memberId = api.me(member).id();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        assertThat(database.cachedFamilyAccesses(familyId, memberId)).contains("SHOW_TASKS");

        var status = api.leaveFamily(member, familyId);

        assertThat(status).isEqualTo(NO_CONTENT);
        assertThat(database.familyRows(familyId).memberships()).isOne();
        assertThat(api.families(member)).isEmpty();
        assertThat(database.cachedFamilyAccesses(familyId, memberId)).isNull();
    }

    @Test
    void shouldRejectLeaveWhenMemberOwnsFamily() {
        var owner = api.register("owner").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();

        var status = api.leaveFamily(owner, familyId);

        assertThat(status).isEqualTo(CONFLICT);
        assertThat(database.familyRows(familyId).memberships()).isOne();
    }

    @Test
    void shouldPublishUpdatedAccessesWhenOwnerChangesRole() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var memberId = api.me(member).id();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        api.join(member, api.invite(owner, invitation(familyId)));
        var role = api.role(owner, familyId, "Участник");
        var request = roleWithoutAccesses(role.getId(), familyId, role.getName());

        api.updateRole(owner, request);

        assertThat(database.cachedFamilyAccesses(familyId, memberId)).isEqualTo("[]");
        assertThat(api.activeTasksStatus(member, familyId.toString())).isEqualTo(FORBIDDEN);
    }

    @Test
    void shouldRemoveDeletedRolePermissionsFromRedis() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var memberId = api.me(member).id();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var membership = api.join(member, api.invite(owner, invitation(familyId)));
        var admin = api.role(owner, familyId, "Админ");
        api.attachRole(owner, assignRole(familyId, membership.getId(), admin.getName()));
        assertThat(database.cachedFamilyAccesses(familyId, memberId)).contains("MANAGE_ROLE");

        var measured = database.measureQueries(() -> api.deleteRole(owner, removeRole(familyId, admin.getId())));

        assertThat(measured.result()).isEqualTo(NO_CONTENT);
        assertThat(measured.statements()).isLessThanOrEqualTo(6);
        assertThat(database.cachedFamilyAccesses(familyId, memberId))
                .contains("SHOW_TASKS").doesNotContain("MANAGE_ROLE");
    }

    @Test
    void shouldReturnCurrentRolesWhenRoleIsDetached() {
        var owner = api.register("owner").getToken();
        var member = api.register("member").getToken();
        var familyId = api.createFamily(owner, "Семья").getFamily().id();
        var membership = api.join(member, api.invite(owner, invitation(familyId)));
        var request = assignRole(familyId, membership.getId(), "Админ");
        var withAdmin = api.attachRole(owner, request);

        var withoutAdmin = api.detachRole(owner, request);

        assertThat(withAdmin.getRoles()).extracting(RoleResponse::getName).containsExactlyInAnyOrder("Админ", "Участник");
        assertThat(withoutAdmin.getRoles()).extracting(RoleResponse::getName).containsExactly("Участник");
        assertThat(withoutAdmin.getFamily().memberCount()).isEqualTo(2);
    }

    @Test
    void shouldDeleteOnlyExpiredInvitationsWhenCleaningMultipleFamilies() {
        var owner = api.register("owner").getToken();
        var firstFamily = api.createFamily(owner, "Первая семья").getFamily().id();
        var secondFamily = api.createFamily(owner, "Вторая семья").getFamily().id();
        var thirdFamily = api.createFamily(owner, "Третья семья").getFamily().id();
        api.invite(owner, invitation(firstFamily));
        api.invite(owner, invitation(secondFamily));
        api.invite(owner, invitation(thirdFamily));
        database.expireInvitation(firstFamily);
        database.expireInvitation(secondFamily);

        invitationCleanup.cleanExpiredInvitations();

        assertThat(database.familyRows(firstFamily).invitations()).isZero();
        assertThat(database.familyRows(secondFamily).invitations()).isZero();
        assertThat(database.familyRows(thirdFamily).invitations()).isOne();
    }
}
