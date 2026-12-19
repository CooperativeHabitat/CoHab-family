package by.magofrays.service;

import by.magofrays.dto.request.CreateUpdateTaskRequest;
import by.magofrays.dto.request.DeleteTaskRequest;
import by.magofrays.dto.request.MarkCheckTaskRequest;
import by.magofrays.dto.response.ReadTaskDto;
import by.magofrays.dto.response.NotificationMessage;
import by.magofrays.dto.request.TaskFilters;
import by.magofrays.entity.FamilyMember;
import by.magofrays.entity.Task;
import by.magofrays.exception.BusinessException;
import by.magofrays.mapper.TaskMapper;
import by.magofrays.repository.FamilyMemberRepository;
import by.magofrays.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskService {
    private final TaskRepository taskRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final TaskMapper taskMapper;
    private final NotificationService notificationService;
    private final AccessService accessService;

    @Transactional(readOnly = true)
    public List<ReadTaskDto> getTasksByIssuedToId(UUID id) {
        return taskRepository.findAssignedTo(id).stream().map(taskMapper::toDto).toList();
    }

    @Transactional
    public ReadTaskDto createTask(CreateUpdateTaskRequest taskDto, UUID memberId) {
        log.debug("Member: {} trying to create task", memberId);
        var createdBy = accessService.requireMembership(taskDto.familyId(), memberId);

        var task = taskMapper.toEntity(taskDto);
        if (taskDto.issuedTo() != null) {
            task.setIssuedTo(requireAssignee(taskDto.issuedTo(), taskDto.familyId()));
        } else {
            task.setIssuedTo(createdBy);
        }
        task.setCreatedBy(createdBy);
        task.setCreatedDate(LocalDateTime.now());
        task.setIsChecked(false);
        task.setIsMarked(false);
        task = taskRepository.save(task);
        log.info("Member: {} created task", createdBy.getId());
        notificationService.sendNotificationFamily(new NotificationMessage.Content("create-task",
                "%s создал задачу".formatted(createdBy.getMember().getUsername()),
                getClass().getSimpleName()),
                createdBy.getFamily(),
                createdBy.getMember().getId());
        notificationService.sendNotificationTask(new NotificationMessage.Content("assign-task",
                "Задача назначена на вас",
                getClass().getSimpleName()),
                task, createdBy.getMember().getId());
        return taskMapper.toDto(task);
    }

    private Task getTask(UUID taskId) {
        return taskRepository.findWithParticipants(taskId)
                .orElseThrow(() -> {
                    log.debug("Task: {} to update does not exist", taskId);
                    return new BusinessException(HttpStatus.NOT_FOUND, "Задачи с id: " + taskId + " не существует");
                });
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReadTaskDto updateTask(CreateUpdateTaskRequest taskDto, UUID memberId) {
        log.debug("Member: {} trying to update task: {}", memberId, taskDto.taskId());
        var familyMember = accessService.requireMembership(taskDto.familyId(), memberId);
        var task = requireFamilyTask(taskDto.taskId(), taskDto.familyId());
        if (taskDto.issuedTo() != null) {
            task.setIssuedTo(requireAssignee(taskDto.issuedTo(), taskDto.familyId()));
        }
        if (taskDto.taskName() != null) {
            task.setTaskName(taskDto.taskName());
        }
        if (taskDto.description() != null) {
            task.setDescription(taskDto.description());
        }
        if (taskDto.dueDate() != null) {
            task.setDueDate(taskDto.dueDate());
        }
        log.info("Member: {} updating task: {}", memberId, taskDto.taskId());
        task = taskRepository.save(task);
        notificationService.sendNotificationFamily(new NotificationMessage.Content("update-task",
                "%s обновил задачу".formatted(familyMember.getMember().getUsername()),
                getClass().getSimpleName()),
                familyMember.getFamily(),
                familyMember.getMember().getId()
        );
        if (taskDto.issuedTo() != null) {
            notificationService.sendNotificationTask(new NotificationMessage.Content("assign-task",
                    "%s назначил на %s задачу %s"
                            .formatted(familyMember.getMember().getUsername(),
                                    task.getIssuedTo().getMember().getUsername(),
                                    task.getTaskName()),
                    getClass().getSimpleName()),
                    task,
                    familyMember.getMember().getId()
            );
        }
        return taskMapper.toDto(task);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markOrCheckTask(MarkCheckTaskRequest markTaskDto, UUID memberId) {
        if (markTaskDto.taskMarked() == null && markTaskDto.taskChecked() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "В запросе должна быть отметка проверки либо отметка выполненности!");
        }
        var task = getTask(markTaskDto.taskId());
        String result = "";
        boolean isMarked = false;
        if (markTaskDto.taskMarked() != null) {
            isMarked = true;
            if (!task.getIssuedTo().getMember().getId().equals(memberId)) {

                throw new BusinessException(HttpStatus.BAD_REQUEST,
                        "На пользователя с id: " + memberId + " задача с id: " + markTaskDto.taskId() + " не назначена!");
            } else {
                if (task.getIsChecked() != null && task.getIsChecked()) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST,
                            "Задача с id: " + markTaskDto.taskId() + " уже проверена!");
                }
                task.setIsMarked(markTaskDto.taskMarked());
                if (task.getIsMarked()) {
                    result = "выполнил задачу:";
                } else {
                    result = "убрал отметку выполнения задачи:";
                }
            }
        } else {
            if (markTaskDto.taskChecked() != null && !task.getCreatedBy().getMember().getId().equals(memberId)) {
                throw new BusinessException(HttpStatus.BAD_REQUEST,
                        "Пользователь с id: " + memberId + " не создавал задачу с id: " + markTaskDto.taskId() + "!");
            } else {
                if (task.getIsMarked() != null && !task.getIsMarked()) {
                    task.setIsMarked(markTaskDto.taskChecked());
                }
                task.setIsChecked(markTaskDto.taskChecked());
            }

            if (task.getIsChecked()) {
                result = "проверил задачу:";
            } else {
                result = "убрал отметку проверки задачи:";
            }

        }
        task = taskRepository.save(task);
        notificationService.sendNotificationTask(new NotificationMessage.Content("mark-check-task",
                "%s %s %s"
                        .formatted(isMarked ? task.getCreatedBy().getMember().getUsername() : task.getIssuedTo().getMember().getUsername(),
                                result,
                                task.getTaskName()),
                getClass().getSimpleName()),
                task,
                isMarked ? task.getIssuedTo().getMember().getId() : task.getCreatedBy().getMember().getId());
        log.info("Member has commited '{}' to task {}", result, task.getId());

    }

    @Transactional(readOnly = true)
    public List<ReadTaskDto> getFamilyTasks(UUID familyId, TaskFilters filters) {
        if (filters.dueFrom() != null && filters.dueTo() != null && filters.dueFrom().isAfter(filters.dueTo())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "dueFrom должен быть не позже dueTo");
        }
        return taskRepository.findFamilyTasks(familyId, filters.checked(), filters.marked(), filters.issuedTo(),
                        filters.createdBy(), filters.dueFrom(), filters.dueTo())
                .stream().map(taskMapper::toDto).toList();
    }

    @Transactional
    public void deleteTask(DeleteTaskRequest taskDto, UUID memberId) {
        var familyMember = accessService.requireMembership(taskDto.familyId(), memberId);
        var task = requireFamilyTask(taskDto.taskId(), taskDto.familyId());
        log.debug("Trying to delete task with id {}", taskDto.taskId());
        taskRepository.delete(task);
        notificationService.sendNotificationFamily(new NotificationMessage.Content("delete-task",
                "%s удалил задачу %s"
                        .formatted(familyMember.getMember().getUsername(), task.getTaskName()),
                getClass().getSimpleName()),
                familyMember.getFamily(),
                familyMember.getMember().getId()
        );
        log.info("Task with id {} was deleted", taskDto.taskId());
    }

    private FamilyMember requireAssignee(UUID familyMemberId, UUID familyId) {
        return familyMemberRepository.findFamilyMembership(familyMemberId, familyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                        "Участника с id " + familyMemberId + " нет в семье " + familyId));
    }

    private Task requireFamilyTask(UUID taskId, UUID familyId) {
        return taskRepository.findFamilyTask(taskId, familyId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Задачи с id " + taskId + " нет в семье " + familyId));
    }
}
