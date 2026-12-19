package by.magofrays.controller;

import by.magofrays.dto.request.UpdatePersonalInfoRequest;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.security.MemberPrincipal;
import by.magofrays.service.MemberService;
import by.magofrays.service.PersonalInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/member")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
    private final PersonalInfoService profiles;

    @GetMapping("/")
    public ResponseEntity<ReadMemberDto> findByUsername(@AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(memberService.getMember(principal.getId()));
    }

    @GetMapping("/families")
    public ResponseEntity<List<ReadFamilyMemberDto>> getFamilies(@AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(memberService.getFamilyMembers(principal.getId()));
    }

    @GetMapping("/hasFamily")
    public ResponseEntity<Boolean> hasFamily(@AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(memberService.memberHasFamily(principal.getId()));
    }

    @PutMapping
    public ResponseEntity<ReadMemberDto> update(@Valid UpdatePersonalInfoRequest request,
                                              @AuthenticationPrincipal MemberPrincipal principal) {
        return ResponseEntity.ok(profiles.updatePersonalInfo(principal.getId(), request));
    }

}
