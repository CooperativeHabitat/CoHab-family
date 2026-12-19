package by.magofrays.mapper;

import by.magofrays.dto.response.MemberDto;
import by.magofrays.dto.response.ReadFamilyDto;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.dto.request.RegistrationRequest;
import by.magofrays.dto.response.SmallFamilyMemberDto;
import by.magofrays.entity.Family;
import by.magofrays.entity.FamilyMember;
import by.magofrays.entity.GlobalAuthority;
import by.magofrays.entity.Member;
import by.magofrays.entity.PersonalInfo;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", uses = {PersonalInfoMapper.class, RoleMapper.class})
public abstract class MemberMapper {

    public abstract List<ReadFamilyMemberDto> toMembershipDtos(List<FamilyMember> memberships);

    public abstract ReadFamilyMemberDto toMembershipDto(FamilyMember membership);

    protected abstract MemberDto toMemberDto(Member member);

    @Mapping(target = "createdBy", source = "createdBy.id")
    @Mapping(target = "memberCount", expression = "java(family.getMembers().size())")
    protected abstract ReadFamilyDto toFamilyDto(Family family);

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
