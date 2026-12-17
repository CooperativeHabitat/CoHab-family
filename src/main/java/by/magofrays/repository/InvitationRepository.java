package by.magofrays.repository;

import by.magofrays.entity.Invitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {
    @Query("select i.familyId from Invitation i where i.invitationCode = :invitationCode")
    Optional<UUID> findFamilyIdByInvitationCode(String invitationCode);

    List<Invitation> findAllByExpiresAtLessThanEqualOrderByFamilyId(LocalDateTime expiresAt);

    long deleteByInvitationCodeAndExpiresAtLessThanEqual(String invitationCode, LocalDateTime expiresAt);
}
