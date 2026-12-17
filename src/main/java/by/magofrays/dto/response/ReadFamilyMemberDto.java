package by.magofrays.dto.response;

import lombok.Builder;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadFamilyMemberDto {
    UUID id;
    MemberDto member;
    ReadFamilyDto family;
    List<RoleResponse> roles;
    private LocalDateTime addedAt;
}
