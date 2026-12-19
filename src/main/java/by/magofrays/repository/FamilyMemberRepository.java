package by.magofrays.repository;

import by.magofrays.entity.FamilyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, UUID> {
    String MEMBERSHIP_DETAILS = """
            select fm from FamilyMember fm
            join fetch fm.family f join fetch f.createdBy owner left join fetch owner.personalInfo
            left join fetch f.members
            join fetch fm.member m left join fetch m.personalInfo
            left join fetch fm.roles r left join fetch r.familyMembers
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

    @Query(MEMBERSHIP_DETAILS + "where f.id = :familyId")
    List<FamilyMember> findFamilyMemberships(UUID familyId);

    @Query(MEMBERSHIP_DETAILS + "where m.id = :memberId")
    List<FamilyMember> findMemberMemberships(UUID memberId);

    @Query(MEMBERSHIP_DETAILS + "where fm.id = :membershipId")
    Optional<FamilyMember> findMembershipDetails(UUID membershipId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from FamilyMember fm where fm.id = :id")
    void deleteMembership(UUID id);
}
