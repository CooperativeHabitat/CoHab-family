package by.magofrays.dto.response;

import by.magofrays.entity.Authority;
import by.magofrays.entity.SuperRole;
import lombok.Builder;

import java.util.List;
import java.util.UUID;

@Builder
public record ReadMemberDto(
        UUID id,
        String username,
        String email,
        PersonalInfoDto personalInfo,
        List<GlobalAuthority> pr
) {
}
