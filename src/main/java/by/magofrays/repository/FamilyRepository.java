package by.magofrays.repository;

import by.magofrays.entity.Family;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FamilyRepository extends JpaRepository<Family, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Family f where f.id = :familyId")
    Optional<Family> findForUpdate(UUID familyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Family f where f.id in :familyIds order by f.id")
    List<Family> lockFamilies(Collection<UUID> familyIds);

    @Query("""
            select f from Family f join fetch f.createdBy owner left join fetch owner.personalInfo
            left join fetch f.members fm left join fetch fm.member m left join fetch m.personalInfo
            where f.id in :familyIds
            """)
    List<Family> fetchMemberships(Collection<UUID> familyIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Family f where f.id = :familyId")
    void deleteWithDependents(UUID familyId);

    @Query("select f.createdBy.id from Family f where f.id = :familyId")
    Optional<UUID> findOwnerId(UUID familyId);

    @Query("select count(f) > 0 from Family f where f.createdBy.id = :creatorId and f.familyName = :familyName")
    boolean existsByOwnerAndName(UUID creatorId, String familyName);
}
