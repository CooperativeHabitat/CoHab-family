package by.magofrays.controller;

import by.magofrays.dto.request.CreateUpdateTaskRequest;
import by.magofrays.dto.request.DeleteTaskRequest;
import by.magofrays.dto.request.MarkCheckTaskRequest;
import by.magofrays.dto.request.TaskFilters;
import by.magofrays.dto.response.ReadTaskDto;
import by.magofrays.security.CurrentMember;
import by.magofrays.security.MemberPrincipal;
import by.magofrays.service.TaskService;
import by.magofrays.validation.CreateTaskGroup;
import by.magofrays.validation.UpdateGroup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/task")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;

    @GetMapping
    public ResponseEntity<List<ReadTaskDto>> getTasksByMember() {
        return ResponseEntity.ok(taskService.getTasksByIssuedToId(CurrentMember.principal().getId()));
    }

    @PostMapping("/create")
    public ResponseEntity<ReadTaskDto> createTask(@AuthenticationPrincipal MemberPrincipal principal,
                                                  @Validated(CreateTaskGroup.class) @RequestBody CreateUpdateTaskRequest createTaskDto) {
        UUID memberId = principal.getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(createTaskDto, memberId));
    }

    @PutMapping("/update")
    public ResponseEntity<ReadTaskDto> changeTask(@AuthenticationPrincipal MemberPrincipal principal,
                                  @Validated({UpdateGroup.class}) @RequestBody CreateUpdateTaskRequest updateTaskDto
                                  ) {
        UUID memberId = principal.getId();
        return ResponseEntity.ok(taskService.updateTask(updateTaskDto, memberId));

    }


    @PostMapping("/mark-check")
    public void markOrCheckTask(
            @AuthenticationPrincipal MemberPrincipal principal,
            @Validated @RequestBody MarkCheckTaskRequest markOrCheckTaskDto) {
        taskService.markOrCheckTask(markOrCheckTaskDto, principal.getId());
    }

    @GetMapping("/{familyId}")
    public ResponseEntity<List<ReadTaskDto>> getFamilyTasks(@PathVariable UUID familyId,
                                            @ParameterObject @ModelAttribute TaskFilters filters) {
        return ResponseEntity.ok(taskService.getFamilyTasks(familyId, filters));
    }

    @GetMapping("/{familyId}/active")
    @Operation(summary = "Получить актуальные задачи семьи",
            description = "Все непроверенные задачи семьи, включая просроченные, по возрастанию дедлайна.")
    @ApiResponse(responseCode = "200", description = "Список задач, пустой, если все задачи проверены")
    @ApiResponse(responseCode = "400", description = "Некорректный идентификатор семьи")
    @ApiResponse(responseCode = "401", description = "Требуется JWT")
    @ApiResponse(responseCode = "403", description = "Требуется разрешение SHOW_TASKS")
    @ApiResponse(responseCode = "404", description = "Семья не найдена")
    public List<ReadTaskDto> getActiveFamilyTasks(
            @PathVariable UUID familyId, @ParameterObject @ModelAttribute TaskFilters filters) {
        return taskService.getFamilyTasks(familyId, filters.unchecked());
    }

    @DeleteMapping
    public ResponseEntity<?> deleteTask(
            @Validated @RequestBody DeleteTaskRequest deleteTaskRequest,
            @AuthenticationPrincipal MemberPrincipal principal
    ) {
        UUID memberId = principal.getId();
        taskService.deleteTask(deleteTaskRequest, memberId);
        return ResponseEntity.noContent().build();
    }
}
