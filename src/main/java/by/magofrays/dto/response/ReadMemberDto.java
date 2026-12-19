package by.magofrays.dto.response;

import lombok.Builder;

import java.util.List;
import java.util.UUID;

@Builder
public record ReadMemberDto(
        UUID id,
        String username,
        PersonalInfoDto personalInfo,
        List<String> globalAuthorities
) {
}
