package by.magofrays.service;

import by.magofrays.configuration.FamilyProperties;
import by.magofrays.configuration.UserProperties;
import by.magofrays.dto.request.CreateInvitationRequest;
import by.magofrays.dto.request.CreateUpdateFamilyRequest;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.NotificationMessage;
import by.magofrays.entity.Family;
import by.magofrays.entity.FamilyMember;
import by.magofrays.entity.Invitation;
import by.magofrays.entity.Member;
import by.magofrays.exception.BusinessException;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.security.GlobalAuthorities;
import by.magofrays.repository.FamilyMemberRepository;
import by.magofrays.repository.FamilyRepository;
import by.magofrays.repository.InvitationRepository;
import by.magofrays.repository.MemberRepository;
import by.magofrays.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FamilyService {
    private final FamilyRepository familyRepository;
    private final MemberMapper memberMapper;
    private final UserProperties userProperties;
    private final FamilyProperties familyProperties;
    private final MemberRepository memberRepository;
    private final RoleRepository roleRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InvitationRepository invitationRepository;
    private final RoleService roleService;
    private final AccessService accessService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<ReadFamilyMemberDto> getFamilyMembers(UUID familyId) {
        return memberMapper.toMembershipDtos(familyMemberRepository.findFamilyMemberships(familyId));
    }

    @Transactional
    public Invitation createInvitation(CreateInvitationRequest request, UUID memberId) {
        var family = requireFamilyForUpdate(request.familyId());
        var creator = accessService.requireMembership(family.getId(), memberId);
        var invitation = invitationRepository.findById(family.getId()).orElseGet(Invitation::new);
        invitation.setFamilyId(family.getId());
        invitation.setInvitationCode(RandomStringUtils.secure().nextAlphanumeric(8));
        invitation.setNumMembers(request.numMembers());
        invitation.setExpiresAt(request.expiresAt());
        notificationService.sendNotificationFamily(new NotificationMessage.Content("create-invitation",
                "%s создал код-приглашение".formatted(creator.getMember().getUsername()),
                getClass().getSimpleName()), family, memberId);
        return invitationRepository.save(invitation);
    }

    @Transactional
    public ReadFamilyMemberDto getIntoFamilyByInvitation(String invitationCode, UUID memberId) {
        var familyId = invitationRepository.findFamilyIdByInvitationCode(invitationCode)
                .orElseThrow(this::invitationNotFound);
        var family = requireFamilyForUpdate(familyId);
        var invitation = invitationRepository.findById(familyId)
                .filter(value -> value.getInvitationCode().equals(invitationCode))
                .filter(value -> value.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(this::invitationNotFound);
        if (familyMemberRepository.memberInFamily(memberId, familyId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Пользователь уже состоит в этой семье!");
        }
        if (family.getMembers().size() >= familyProperties.getMaxMemberNum()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "В семье достигнут лимит участников");
        }
        var member = requireMember(memberId);
        var familyMember = addMemberToFamily(family, member);
        accessService.updateAccesses(familyId, memberId);
        if (invitation.getNumMembers() == 1) {
            invitationRepository.delete(invitation);
        } else {
            invitation.setNumMembers(invitation.getNumMembers() - 1);
        }
        notificationService.sendNotificationFamily(new NotificationMessage.Content("invite-member",
                "%s вступил в семью по коду-приглашению".formatted(member.getUsername()),
                getClass().getSimpleName()), family, memberId);
        return membershipDto(familyMember.getId());
    }

    @Transactional
    public ReadFamilyMemberDto createFamily(String familyName, UUID memberId) {
        var owner = requireMember(memberId);
        if (familyMemberRepository.countMemberships(memberId) >= userProperties.getMaxFamilies()
                && owner.getGlobalAuthorities().stream().noneMatch(role -> GlobalAuthorities.ADMIN.equals(role.getName()))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Пользователь не может создать более " + userProperties.getMaxFamilies() + " семей!");
        }
        ensureNameAvailable(familyName, memberId);
        var family = familyRepository.save(Family.builder().familyName(familyName).createdBy(owner).build());
        var roles = roleService.createBaseRoles(family);
        var ownerFamilyMember = addMemberToFamily(family, owner);
        ownerFamilyMember.addRole(roles.getFirst());
        roles.getFirst().addFamilyMember(ownerFamilyMember);
        accessService.updateAccesses(family.getId(), memberId);
        notificationService.sendNotificationFamily(new NotificationMessage.Content("create-family", "Семья была создана",
                getClass().getSimpleName()), family, null);
        return membershipDto(ownerFamilyMember.getId());
    }

    @Transactional
    public ReadFamilyMemberDto updateFamily(CreateUpdateFamilyRequest request, UUID memberId) {
        var family = requireFamilyForUpdate(request.familyId());
        var familyMember = accessService.requireMembership(family.getId(), memberId);
        if (!family.getFamilyName().equals(request.familyName())) {
            ensureNameAvailable(request.familyName(), family.getCreatedBy().getId());
            family.setFamilyName(request.familyName());
        }
        return membershipDto(familyMember.getId());
    }

    @Transactional
    public void deleteFamily(UUID familyId, UUID memberId) {
        var family = requireFamilyForUpdate(familyId);
        if (!family.getCreatedBy().getId().equals(memberId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Удалить семью может только её владелец");
        }
        familyMemberRepository.findMemberIds(familyId).forEach(memberIdToEvict ->
                accessService.evictAccesses(familyId, memberIdToEvict));
        familyRepository.deleteWithDependents(familyId);
    }

    @Transactional
    public void leaveFamily(UUID familyId, UUID memberId) {
        var family = requireFamilyForUpdate(familyId);
        if (family.getCreatedBy().getId().equals(memberId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Владелец может удалить семью");
        }
        var membership = accessService.requireMembership(familyId, memberId);
        notificationService.sendNotificationFamily(new NotificationMessage.Content("leave-family",
                "%s вышел из семьи".formatted(membership.getMember().getUsername()), getClass().getSimpleName()),
                family, memberId);
        deleteMembership(familyId, membership);
    }

    @Transactional
    public void removeMember(UUID familyId, UUID membershipId, UUID ownerId) {
        var family = requireFamilyForUpdate(familyId);
        if (!family.getCreatedBy().getId().equals(ownerId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Исключить участника может только владелец семьи");
        }
        var membership = familyMemberRepository.findFamilyMembership(membershipId, familyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Членство в семье не найдено"));
        var member = membership.getMember();
        if (member.getId().equals(ownerId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Владельца нельзя исключить из семьи");
        }
        notificationService.sendNotificationFamily(new NotificationMessage.Content("remove-family-member",
                "%s исключён из семьи".formatted(member.getUsername()), getClass().getSimpleName()), family, null);
        deleteMembership(familyId, membership);
    }

    private void deleteMembership(UUID familyId, FamilyMember membership) {
        accessService.evictAccesses(familyId, membership.getMember().getId());
        familyMemberRepository.deleteMembership(membership.getId());
    }

    private ReadFamilyMemberDto membershipDto(UUID membershipId) {
        return familyMemberRepository.findMembershipDetails(membershipId).map(memberMapper::toMembershipDto).orElseThrow();
    }

    private FamilyMember addMemberToFamily(Family family, Member member) {
        var familyMember = FamilyMember.builder().family(family).member(member).build();
        var role = roleRepository.findRoleByName(familyProperties.getUserRoleName(), family.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                        "Отсутствует основная роль: " + familyProperties.getUserRoleName()));
        familyMember.addRole(role);
        family.addMember(familyMember);
        familyMemberRepository.save(familyMember);
        role.addFamilyMember(familyMember);
        return familyMember;
    }

    private Family requireFamilyForUpdate(UUID familyId) {
        return familyRepository.findForUpdate(familyId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Семьи с id " + familyId + " не существует"));
    }

    private Member requireMember(UUID memberId) {
        return memberRepository.findById(memberId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Пользователь с id " + memberId + " не существует"));
    }

    private void ensureNameAvailable(String familyName, UUID creatorId) {
        if (familyRepository.existsByOwnerAndName(creatorId, familyName)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Семья с таким названием уже существует");
        }
    }

    private BusinessException invitationNotFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "Код приглашения не существует или срок его действия истёк");
    }
}
