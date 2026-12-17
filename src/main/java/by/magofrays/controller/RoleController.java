package by.magofrays.controller;

import by.magofrays.dto.request.DeleteRoleRequest;
import by.magofrays.dto.request.AttachRoleRequest;
import by.magofrays.dto.request.CreateUpdateRoleRequest;
import by.magofrays.dto.response.AccessResponse;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.RoleResponse;
import by.magofrays.entity.Access;
import by.magofrays.security.MemberPrincipal;
import by.magofrays.service.RoleService;
import by.magofrays.validation.UpdateGroup;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@RestController
@RequiredArgsConstructor
@RequestMapping("api/role")
public class RoleController {
    private final RoleService roleService;


    @GetMapping("{familyId}")
    public ResponseEntity<List<RoleResponse>> getFamilyRoles(
            @PathVariable @NotNull UUID familyId, @AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(roleService.getFamilyRoles(familyId, principal.getId()));
    }

    @GetMapping("/accesses")
    public ResponseEntity<List<AccessResponse>> getAccesses() {
        return ResponseEntity.ok(Stream.of(Access.values())
                .map(access ->
                        new AccessResponse(
                                access.name(),
                                access.getDescription()))
                .toList());
    }

    @PostMapping
    public ResponseEntity<RoleResponse> createRole(
            @RequestBody @Validated CreateUpdateRoleRequest request,
            @AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roleService.createRole(request, principal.getId()));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteRole(@RequestBody @Validated DeleteRoleRequest request,
                                          @AuthenticationPrincipal MemberPrincipal principal) {
        roleService.deleteRole(request, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping
    public ResponseEntity<RoleResponse> updateRole(
            @RequestBody @Validated({UpdateGroup.class}) CreateUpdateRoleRequest request,
            @AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(roleService.updateRole(request, principal.getId()));
    }

    @PostMapping("/attach")
    public ResponseEntity<ReadFamilyMemberDto> attachRole(
            @RequestBody @Validated AttachRoleRequest request,
            @AuthenticationPrincipal MemberPrincipal principal
    ) {
        return ResponseEntity.ok(roleService.attachRoleToMember(request, principal.getId()));
    }

    @PostMapping("/detach")
    public ResponseEntity<ReadFamilyMemberDto> detachRole(
            @RequestBody @Validated AttachRoleRequest request,
            @AuthenticationPrincipal MemberPrincipal principal
    ) {
        return ResponseEntity.ok(roleService.detachRoleFromMember(request, principal.getId()));
    }
}
