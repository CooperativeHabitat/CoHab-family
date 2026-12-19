package by.magofrays.mapper;

import by.magofrays.dto.request.CreateUpdateRoleRequest;
import by.magofrays.dto.response.AccessResponse;
import by.magofrays.dto.response.RoleResponse;
import by.magofrays.entity.Access;
import by.magofrays.entity.Role;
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

    @Mapping(target = "memberCount", expression = "java(role.getFamilyMembers().size())")
    RoleResponse toDto(Role role);

    default AccessResponse describeAccess(String name) {
        var access = Access.valueOf(name);
        return new AccessResponse(access.name(), access.getDescription());
    }
}
