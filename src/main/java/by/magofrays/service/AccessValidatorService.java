package by.magofrays.service;

import by.magofrays.entity.Access;
import by.magofrays.entity.FamilyMember;
import by.magofrays.exception.BusinessException;
import by.magofrays.repository.FamilyRepository;
import by.magofrays.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccessValidatorService {
    private final AccessService accesses;
    private final FamilyRepository families;
    private final TaskRepository tasks;

    public void requireMembership(UUID familyId, UUID memberId) {
        membership(familyId, memberId);
    }

    public void requireAccess(UUID familyId, UUID memberId, Access permission) {
        requireAccess(membership(familyId, memberId), permission);
    }

    public void requireTaskCreation(UUID familyId, UUID memberId, boolean assigning) {
        var member = membership(familyId, memberId);
        requireAccess(member, Access.CREATE_TASK);
        if (assigning) {
            requireAccess(member, Access.ASSIGN_TASK);
        }
    }

    public void requireTaskChange(UUID familyId, UUID taskId, UUID memberId, Access permission, boolean assigning) {
        var member = membership(familyId, memberId);
        if (!tasks.isAuthor(familyId, taskId, member.getId())) {
            requireAccess(member, permission);
        }
        if (assigning) {
            requireAccess(member, Access.ASSIGN_TASK);
        }
    }

    public void requireFamilyOwner(UUID familyId, UUID memberId) {
        if (!ownerId(familyId).equals(memberId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Удалить семью может только её владелец");
        }
    }

    public void requireTaskProgress(UUID taskId, UUID memberId, boolean marking, boolean checking) {
        if (!marking && !checking) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "В запросе должна быть отметка проверки либо выполнения");
        }
        var task = tasks.findWithParticipants(taskId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Задачи с id " + taskId + " не существует"));
        var participant = marking ? task.getIssuedTo() : task.getCreatedBy();
        if (!participant.getMember().getId().equals(memberId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    marking ? "Отметить выполнение может исполнитель" : "Проверить задачу может её автор");
        }
    }

    private FamilyMember membership(UUID familyId, UUID memberId) {
        ownerId(familyId);
        return accesses.requireMembership(familyId, memberId);
    }

    private UUID ownerId(UUID familyId) {
        return families.findOwnerId(familyId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Семьи с id " + familyId + " не существует"));
    }

    private void requireAccess(FamilyMember member, Access permission) {
        boolean owner = member.getFamily().getCreatedBy().getId().equals(member.getMember().getId());
        if (!owner && !accesses.accesses(member).contains(permission.name())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Требуется разрешение " + permission.name());
        }
    }
}
