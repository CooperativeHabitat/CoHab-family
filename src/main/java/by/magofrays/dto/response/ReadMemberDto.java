package by.magofrays.dto.response;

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
        SuperRole superRole,
        List<String> globalAuthorities
) {
}
