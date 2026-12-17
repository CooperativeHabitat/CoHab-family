package by.magofrays.repository;

import by.magofrays.entity.Family;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface FamilyRepository extends JpaRepository<Family, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Family f where f.id = :familyId")
    Optional<Family> findForUpdate(UUID familyId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Family f where f.id = :familyId")
    void deleteWithDependents(UUID familyId);

    boolean existsByCreatedBy_IdAndFamilyName(UUID creatorId, String familyName);
}
