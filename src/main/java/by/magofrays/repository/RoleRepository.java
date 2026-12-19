package by.magofrays.repository;

import by.magofrays.entity.Role;
import by.magofrays.repository.projection.RoleSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    @Query("""
            select r from Role r left join fetch r.familyMembers
            where r.name = :roleName and r.family.id = :familyId
            """)
    Optional<Role> findRoleByName(String roleName, UUID familyId);

    @Query("""
            select r from Role r
            left join fetch r.familyMembers fm left join fetch fm.member m left join fetch m.personalInfo
            where r.id = :id and r.family.id = :familyId
            """)
    Optional<Role> findFamilyRole(UUID id, UUID familyId);

    @Query("""
            select new by.magofrays.repository.projection.RoleSummary(
                r.id, r.name, r.value, r.accessList, size(r.familyMembers)
            )
            from Role r where r.family.id = :familyId
            """)
    List<RoleSummary> findFamilyRoleSummaries(UUID familyId);

    @Query("""
            select fm.member.id from Role r join r.familyMembers fm
            where r.id = :roleId and r.family.id = :familyId
            """)
    List<UUID> findAssignedMemberIds(UUID familyId, UUID roleId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Role r where r.id = :roleId and r.family.id = :familyId")
    int deleteFamilyRole(UUID familyId, UUID roleId);
}
