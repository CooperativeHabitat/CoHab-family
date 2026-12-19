package by.magofrays.service;

import by.magofrays.entity.Access;
import by.magofrays.entity.FamilyMember;
import by.magofrays.exception.BusinessException;
import by.magofrays.repository.FamilyRepository;
import by.magofrays.repository.TaskRepository;
import by.magofrays.security.AuthorizationRequestFilter;
import by.magofrays.security.MemberAuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static by.magofrays.security.GlobalAuthorities.VERIFIED_USER;

@Service
public class AccessValidatorService {
    private final AccessService accesses;
    private final FamilyRepository families;
    private final TaskRepository tasks;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate readOnlyTransaction;

    public AccessValidatorService(AccessService accesses, FamilyRepository families, TaskRepository tasks,
                                  JsonMapper jsonMapper, PlatformTransactionManager transactionManager) {
        this.accesses = accesses;
        this.families = families;
        this.tasks = tasks;
        this.jsonMapper = jsonMapper;
        this.readOnlyTransaction = new TransactionTemplate(transactionManager);
        this.readOnlyTransaction.setReadOnly(true);
    }

    public AuthorizationManager<RequestAuthorizationContext> familyAccess(Access permission) {
        return verified(AccessValidatorService::familyId,
                (member, family) -> requireAccess(family, member, permission));
    }

    public AuthorizationManager<RequestAuthorizationContext> familyMembership() {
        return verified(AccessValidatorService::familyId, (member, family) -> membership(family, member));
    }

    public AuthorizationManager<RequestAuthorizationContext> familyOwner() {
        return verified(AccessValidatorService::familyId, (member, family) -> requireFamilyOwner(family, member));
    }

    public AuthorizationManager<RequestAuthorizationContext> bodyAccess(Access permission) {
        return verified(this::requestBody, (member, body) -> requireAccess(id(body, "familyId"), member, permission));
    }

    public AuthorizationManager<RequestAuthorizationContext> taskCreation() {
        return verified(this::requestBody, (member, body) ->
                requireTaskCreation(id(body, "familyId"), member, body.hasNonNull("issuedTo")));
    }

    public AuthorizationManager<RequestAuthorizationContext> taskChange(Access permission) {
        return verified(this::requestBody, (member, body) -> {
            boolean assigning = permission == Access.UPDATE_TASK && body.hasNonNull("issuedTo");
            requireTaskChange(id(body, "familyId"), id(body, "taskId"), member, permission, assigning);
        });
    }

    public AuthorizationManager<RequestAuthorizationContext> taskProgress() {
        return verified(this::requestBody, (member, body) ->
                requireTaskProgress(id(body, "taskId"), member, body.hasNonNull("taskMarked"),
                        body.hasNonNull("taskChecked")));
    }

    private <T> AuthorizationManager<RequestAuthorizationContext> verified(
            Function<RequestAuthorizationContext, T> input, BiConsumer<UUID, T> check) {
        return (authentication, context) -> {
            if (!(authentication.get() instanceof MemberAuthenticationToken token) || !token.isAuthenticated()
                    || token.getAuthorities().stream().noneMatch(role -> VERIFIED_USER.equals(role.getAuthority()))) {
                return new AuthorizationDecision(false);
            }
            var requestInput = input.apply(context);
            var memberId = token.getPrincipal().getId();
            readOnlyTransaction.executeWithoutResult(status -> check.accept(memberId, requestInput));
            return new AuthorizationDecision(true);
        };
    }

    private JsonNode requestBody(RequestAuthorizationContext context) {
        return AuthorizationRequestFilter.json(context.getRequest(), jsonMapper);
    }

    private static UUID familyId(RequestAuthorizationContext context) {
        return id(context.getVariables().get("familyId"), "familyId");
    }

    private static UUID id(JsonNode body, String field) {
        return id(body.path(field).asString(null), field);
    }

    private static UUID id(String value, String field) {
        try {
            if (value != null && value.trim().length() == 36) {
                return UUID.fromString(value.trim());
            }
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Некорректный " + field);
        }
        throw new BusinessException(HttpStatus.BAD_REQUEST, "Некорректный " + field);
    }

    private void requireAccess(UUID familyId, UUID memberId, Access permission) {
        requireAccess(membership(familyId, memberId), permission);
    }

    private void requireTaskCreation(UUID familyId, UUID memberId, boolean assigning) {
        var member = membership(familyId, memberId);
        requireAccess(member, Access.CREATE_TASK);
        if (assigning) {
            requireAccess(member, Access.ASSIGN_TASK);
        }
    }

    private void requireTaskChange(UUID familyId, UUID taskId, UUID memberId, Access permission, boolean assigning) {
        var member = membership(familyId, memberId);
        if (!tasks.isAuthor(familyId, taskId, member.getId())) {
            requireAccess(member, permission);
        }
        if (assigning) {
            requireAccess(member, Access.ASSIGN_TASK);
        }
    }

    private void requireFamilyOwner(UUID familyId, UUID memberId) {
        if (!ownerId(familyId).equals(memberId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Действие доступно только владельцу семьи");
        }
    }

    private void requireTaskProgress(UUID taskId, UUID memberId, boolean marking, boolean checking) {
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
