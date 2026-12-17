package by.magofrays.dto.request;

import by.magofrays.validation.UpdateGroup;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateUpdateFamilyRequest(
        @NotNull(groups = UpdateGroup.class)
        UUID familyId,
        @NotBlank(message = "Название семьи должно быть корректным")
        @Size(max = 255)
        String familyName
) {

}
