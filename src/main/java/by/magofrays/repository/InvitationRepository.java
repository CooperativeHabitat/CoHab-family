package by.magofrays.repository;

import by.magofrays.entity.Invitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {
    @Query("select i.familyId from Invitation i where i.invitationCode = :invitationCode")
    Optional<UUID> findFamilyIdByInvitationCode(String invitationCode);

    @Query("select i.familyId from Invitation i where i.expiresAt <= :now")
    List<UUID> findExpiredFamilyIds(LocalDateTime now);

    @Query("select i.familyId from Invitation i where i.familyId in :familyIds and i.expiresAt <= :now")
    List<UUID> findExpiredFamilyIds(LocalDateTime now, Collection<UUID> familyIds);

    @Modifying
    @Query("delete from Invitation i where i.familyId in :familyIds and i.expiresAt <= :now")
    void deleteExpired(LocalDateTime now, Collection<UUID> familyIds);
}
