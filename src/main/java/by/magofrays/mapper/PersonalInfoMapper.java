package by.magofrays.mapper;

import by.magofrays.dto.response.PersonalInfoDto;
import by.magofrays.entity.PersonalInfo;
import org.mapstruct.Mapper;
@Mapper(componentModel = "spring")
public interface PersonalInfoMapper {
    PersonalInfoDto toDto(PersonalInfo personalInfo);
}
