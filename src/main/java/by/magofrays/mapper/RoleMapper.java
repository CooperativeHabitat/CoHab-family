package by.magofrays.mapper;

import by.magofrays.dto.request.CreateUpdateRoleRequest;
import by.magofrays.dto.response.AccessResponse;
import by.magofrays.dto.response.RoleResponse;
import by.magofrays.entity.Access;
import by.magofrays.entity.Role;
import by.magofrays.repository.projection.RoleSummary;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface RoleMapper {

    @Mapping(target = "name", source = "roleName")
    @Mapping(target = "accessList", source = "accesses")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "family", ignore = true)
    @Mapping(target = "familyMembers", ignore = true)
    Role toEntity(CreateUpdateRoleRequest request);

    default RoleResponse toDto(RoleSummary role) {
        return new RoleResponse(role.id(), role.name(), role.value(), describeAccesses(role.accesses()), role.memberCount());
    }

    default RoleResponse toDto(Role role, int memberCount) {
        return toDto(new RoleSummary(role.getId(), role.getName(), role.getValue(), role.getAccessList(), memberCount));
    }

    static List<AccessResponse> describeAccesses(List<String> accesses) {
        return accesses.stream().map(Access::valueOf)
                .map(access -> new AccessResponse(access.name(), access.getDescription())).toList();
    }
}
