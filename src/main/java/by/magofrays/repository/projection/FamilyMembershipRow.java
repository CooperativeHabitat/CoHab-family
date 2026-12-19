package by.magofrays.repository.projection;

import by.magofrays.dto.response.PersonalInfoDto;
import by.magofrays.dto.response.ReadFamilyDto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record FamilyMembershipRow(
        UUID membershipId,
        LocalDateTime addedAt,
        UUID memberId,
        String username,
        UUID profileId,
        PersonalInfoDto profile,
        ReadFamilyDto family,
        UUID roleId,
        String roleName,
        Integer roleValue,
        List<String> roleAccesses,
        Integer roleMemberCount
) {
}
