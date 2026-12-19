package by.magofrays.mapper;

import by.magofrays.dto.request.CreateUpdateTaskRequest;
import by.magofrays.dto.response.ReadTaskDto;
import by.magofrays.entity.Task;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;


@Mapper(componentModel = "spring", uses = {MemberMapper.class})
public interface TaskMapper {

    ReadTaskDto toDto(Task task);

    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "issuedTo", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdDate", ignore = true)
    @Mapping(target = "isMarked", ignore = true)
    @Mapping(target = "isChecked", ignore = true)
    Task toEntity(CreateUpdateTaskRequest task);

}
