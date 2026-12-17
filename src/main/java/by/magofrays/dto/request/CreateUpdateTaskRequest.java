package by.magofrays.dto.request;

import by.magofrays.validation.CreateTaskGroup;
import by.magofrays.validation.UpdateGroup;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public record CreateUpdateTaskRequest(
    @NotNull(groups = {UpdateGroup.class})
    UUID taskId,
    @NotBlank(groups = CreateTaskGroup.class, message = "Название задачи должно быть корректным")
    @Pattern(regexp = "(?s).*\\S.*", groups = UpdateGroup.class, message = "Название задачи должно быть корректным")
    @Size(max = 255)
    String taskName,
    String description,
    @NotNull
    UUID familyId,
    UUID issuedTo,
    @NotNull(groups = CreateTaskGroup.class)
    @Future(message = "Дедлайн должен быть корректным")
    LocalDateTime dueDate
) {

}
