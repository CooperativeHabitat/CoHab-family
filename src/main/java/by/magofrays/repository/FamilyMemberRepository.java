package by.magofrays.repository;

import by.magofrays.entity.FamilyMember;
import by.magofrays.repository.projection.FamilyMembershipRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, UUID> {
    String MEMBERSHIP_ROWS = """
            select new by.magofrays.repository.projection.FamilyMembershipRow(
                fm.id, fm.addedAt, m.id, m.username, p.id,
                new by.magofrays.dto.response.PersonalInfoDto(p.firstname, p.lastname, p.birthDate, p.email),
                new by.magofrays.dto.response.ReadFamilyDto(f.id, f.familyName, f.createdBy.id, size(f.members)),
                r.id, r.name, r.value, r.accessList, size(r.familyMembers)
            )
            from FamilyMember fm join fm.family f join fm.member m
            left join m.personalInfo p left join fm.roles r
            """;

    @Query("""
            select count(fm) > 0 from FamilyMember fm
            where fm.family.id = :familyId and fm.member.id = :memberId
            """)
    boolean memberInFamily(UUID memberId, UUID familyId);

    @Query("select count(fm) from FamilyMember fm where fm.member.id = :memberId")
    long countMemberships(UUID memberId);

    @Query("select fm.member.id from FamilyMember fm where fm.family.id = :familyId")
    List<UUID> findMemberIds(UUID familyId);

    @Query("""
            select fm from FamilyMember fm
            join fetch fm.family f join fetch f.createdBy owner left join fetch owner.personalInfo
            join fetch fm.member m left join fetch m.personalInfo
            left join fetch fm.roles
            where f.id = :familyId and m.id = :memberId
            """)
    Optional<FamilyMember> findMembership(UUID familyId, UUID memberId);

    @Query("""
            select fm from FamilyMember fm
            join fetch fm.member m left join fetch m.personalInfo
            left join fetch fm.roles
            where fm.family.id = :familyId and m.id in :memberIds
            """)
    List<FamilyMember> findMembershipsWithRoles(UUID familyId, Collection<UUID> memberIds);

    @Query("""
            select fm from FamilyMember fm
            join fetch fm.member m left join fetch m.personalInfo
            left join fetch fm.roles
            where fm.id = :id and fm.family.id = :familyId
            """)
    Optional<FamilyMember> findFamilyMembership(UUID id, UUID familyId);

    @Query(MEMBERSHIP_ROWS + "where f.id = :familyId")
    List<FamilyMembershipRow> findFamilyMemberships(UUID familyId);

    @Query(MEMBERSHIP_ROWS + "where m.id = :memberId")
    List<FamilyMembershipRow> findMemberMemberships(UUID memberId);

    @Query(MEMBERSHIP_ROWS + "where fm.id = :membershipId")
    List<FamilyMembershipRow> findMembershipRows(UUID membershipId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from FamilyMember fm where fm.id = :id")
    void deleteMembership(UUID id);
}
