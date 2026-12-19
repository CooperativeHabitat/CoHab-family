package by.magofrays.service;

import by.magofrays.dto.response.NotificationMessage;
import by.magofrays.entity.Family;
import by.magofrays.repository.FamilyRepository;
import by.magofrays.repository.InvitationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class InvitationCleanupService {
    private final InvitationRepository invitations;
    private final FamilyRepository families;
    private final NotificationService notifications;

    @Transactional
    public void cleanExpiredInvitations() {
        var now = LocalDateTime.now();
        var candidates = invitations.findExpiredFamilyIds(now);
        if (candidates.isEmpty()) {
            return;
        }
        // Invitation creation also locks the family. Check expiry again after acquiring the locks.
        var lockedIds = families.lockFamilies(candidates).stream().map(Family::getId).toList();
        if (lockedIds.isEmpty()) {
            return;
        }
        var expiredIds = invitations.findExpiredFamilyIds(now, lockedIds);
        if (expiredIds.isEmpty()) {
            return;
        }

        invitations.deleteExpired(now, expiredIds);
        var content = new NotificationMessage.Content("delete-invitation", "Код приглашения в семью истёк",
                getClass().getSimpleName());
        families.fetchMemberships(expiredIds).forEach(family -> notifications.sendNotificationFamily(content, family, null));
    }
}
