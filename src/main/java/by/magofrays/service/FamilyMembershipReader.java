package by.magofrays.service;

import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.entity.Family;
import by.magofrays.entity.FamilyMember;
import by.magofrays.entity.Role;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.repository.FamilyRepository;
import by.magofrays.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
class FamilyMembershipReader {
    private final FamilyRepository families;
    private final RoleRepository roles;
    private final MemberMapper mapper;

    List<ReadFamilyMemberDto> toDtos(List<FamilyMember> memberships) {
        // Fetch each bag separately so the DTO counts use complete collections without a Cartesian product.
        var familyIds = memberships.stream().map(FamilyMember::getFamily)
                .filter(family -> !Hibernate.isInitialized(family.getMembers()))
                .map(Family::getId).collect(Collectors.toSet());
        if (!familyIds.isEmpty()) {
            families.fetchMemberships(familyIds);
        }

        var roleIds = memberships.stream().flatMap(member -> member.getRoles().stream())
                .filter(role -> !Hibernate.isInitialized(role.getFamilyMembers()))
                .map(Role::getId).collect(Collectors.toSet());
        if (!roleIds.isEmpty()) {
            roles.fetchMemberships(roleIds);
        }

        return memberships.stream().map(mapper::toDto).toList();
    }

    ReadFamilyMemberDto toDto(FamilyMember membership) {
        return toDtos(List.of(membership)).getFirst();
    }
}
