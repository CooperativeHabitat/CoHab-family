package by.magofrays.mapper;

import by.magofrays.dto.response.MemberDto;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.dto.response.RoleResponse;
import by.magofrays.dto.request.RegistrationRequest;
import by.magofrays.dto.response.SmallFamilyMemberDto;
import by.magofrays.entity.FamilyMember;
import by.magofrays.entity.GlobalAuthority;
import by.magofrays.entity.Member;
import by.magofrays.entity.PersonalInfo;
import by.magofrays.repository.projection.FamilyMembershipRow;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

@Component
@Mapper(componentModel = "spring", uses = PersonalInfoMapper.class)
public abstract class MemberMapper {

    public List<ReadFamilyMemberDto> toMembershipDtos(List<FamilyMembershipRow> rows) {
        var memberships = new LinkedHashMap<UUID, ReadFamilyMemberDto>();
        for (var row : rows) {
            var membership = memberships.computeIfAbsent(row.membershipId(), id -> new ReadFamilyMemberDto(
                    id,
                    new MemberDto(row.memberId(), row.username(), row.profileId() == null ? null : row.profile()),
                    row.family(),
                    new ArrayList<>(),
                    row.addedAt()
            ));
            if (row.roleId() != null) {
                membership.getRoles().add(new RoleResponse(row.roleId(), row.roleName(), row.roleValue(),
                        RoleMapper.describeAccesses(row.roleAccesses()), row.roleMemberCount()));
            }
        }
        return List.copyOf(memberships.values());
    }

    public ReadFamilyMemberDto toMembershipDto(List<FamilyMembershipRow> rows) {
        return toMembershipDtos(rows).getFirst();
    }

    @Mapping(target = "username", source = "member.username")
    @Mapping(target = "personalInfo", source = "member.personalInfo")
    public abstract SmallFamilyMemberDto toSmallDto(FamilyMember familyMember);

    @Mapping(target = "personalInfo", source = "personalInfo")
    public abstract ReadMemberDto toDto(Member member);

    protected String authorityName(GlobalAuthority authority) {
        return authority.getName();
    }

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "personalInfo", ignore = true)
    @Mapping(target = "familyMembers", ignore = true)
    @Mapping(target = "createdFamilies", ignore = true)
    @Mapping(target = "globalAuthorities", ignore = true)
    public abstract Member toEntity(RegistrationRequest registrationRequest);

    public PersonalInfo mapPersonalInfo(RegistrationRequest registrationRequest) {
        return PersonalInfo.builder()
                .firstname(registrationRequest.firstname())
                .lastname(registrationRequest.lastname())
                .birthDate(registrationRequest.birthDate())
                .build();
    }
}
