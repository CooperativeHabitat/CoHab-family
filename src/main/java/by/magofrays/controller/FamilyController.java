package by.magofrays.controller;

import by.magofrays.dto.request.CreateInvitationRequest;
import by.magofrays.dto.request.CreateUpdateFamilyRequest;
import by.magofrays.dto.request.InvitationRequest;
import by.magofrays.dto.response.AccessResponse;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.entity.Access;
import by.magofrays.entity.Invitation;
import by.magofrays.security.MemberPrincipal;
import by.magofrays.service.AccessService;
import by.magofrays.service.FamilyService;
import by.magofrays.validation.UpdateGroup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;


@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/family")
public class FamilyController {
    private final FamilyService familyService;
    private final AccessService accessService;

    @GetMapping("{familyId}/members")
    public ResponseEntity<List<ReadFamilyMemberDto>> getFamilyMembers(@PathVariable UUID familyId) {
        return ResponseEntity.ok(familyService.getFamilyMembers(familyId));
    }

    @GetMapping("/{familyId}/accesses")
    public ResponseEntity<List<AccessResponse>> getMemberAccesses(
            @PathVariable UUID familyId,
            @AuthenticationPrincipal MemberPrincipal principal) {
        UUID memberId = principal.getId();
        return ResponseEntity.ok(
                accessService.findAccesses(familyId, memberId).stream()
                        .map(Access::valueOf)
                        .map(access -> new AccessResponse(access.name(), access.getDescription()))
                        .toList()
        );
    }

    @PostMapping("/create")
    public ResponseEntity<ReadFamilyMemberDto> createFamily(@AuthenticationPrincipal MemberPrincipal principal,
                                                            @RequestBody @Validated CreateUpdateFamilyRequest request) {
        UUID memberId = principal.getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(familyService.createFamily(request.familyName(), memberId));
    }

    @PostMapping("/create-invitation")
    public ResponseEntity<Invitation> createInvitation(
            @RequestBody @Validated CreateInvitationRequest request,
            @AuthenticationPrincipal MemberPrincipal principal) {
        UUID memberId = principal.getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(familyService.createInvitation(request, memberId));
    }

    @PostMapping("/use-invitation")
    public ResponseEntity<ReadFamilyMemberDto> getIntoFamilyByInvitation(
            @RequestBody @Validated InvitationRequest invitationCode,
            @AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(familyService.getIntoFamilyByInvitation(invitationCode.code(), principal.getId()));
    }


    @PutMapping
    public ResponseEntity<ReadFamilyMemberDto> update(
            @AuthenticationPrincipal MemberPrincipal principal,
            @RequestBody @Validated({UpdateGroup.class}) CreateUpdateFamilyRequest request
    ) {
        UUID memberId = principal.getId();
        return ResponseEntity.ok(familyService.updateFamily(request, memberId));
    }

    @DeleteMapping("/{familyId}/members/me")
    @Operation(summary = "Выйти из семьи")
    public ResponseEntity<Void> leave(@PathVariable UUID familyId, @AuthenticationPrincipal MemberPrincipal principal) {
        familyService.leaveFamily(familyId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{familyId}/members/{membershipId}")
    @Operation(summary = "Исключить участника семьи",
            description = "Доступно владельцу семьи. membershipId — идентификатор членства из списка участников.")
    @ApiResponse(responseCode = "204", description = "Участник исключён")
    @ApiResponse(responseCode = "403", description = "Требуются права владельца")
    @ApiResponse(responseCode = "404", description = "Семья или членство не найдены")
    @ApiResponse(responseCode = "409", description = "Владельца нельзя исключить")
    public ResponseEntity<Void> removeMember(@PathVariable UUID familyId, @PathVariable UUID membershipId,
            @AuthenticationPrincipal MemberPrincipal principal) {
        familyService.removeMember(familyId, membershipId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{familyId}")
    @Operation(summary = "Удалить семью",
            description = "Владелец удаляет семью вместе с её задачами, ролями, участниками семьи и приглашением.")
    @ApiResponse(responseCode = "204", description = "Семья удалена")
    @ApiResponse(responseCode = "401", description = "Требуется JWT")
    @ApiResponse(responseCode = "403", description = "Требуются права владельца")
    @ApiResponse(responseCode = "404", description = "Семья не найдена")
    public ResponseEntity<Void> delete(
            @PathVariable UUID familyId,
            @AuthenticationPrincipal MemberPrincipal principal) {
        var memberId = principal.getId();
        familyService.deleteFamily(familyId, memberId);
        return ResponseEntity.noContent().build();
    }
}
