package by.magofrays.service;

import by.magofrays.configuration.FamilyProperties;
import by.magofrays.configuration.UserProperties;
import by.magofrays.dto.request.CreateInvitationRequest;
import by.magofrays.dto.request.CreateUpdateFamilyRequest;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.entity.Access;
import by.magofrays.entity.Family;
import by.magofrays.entity.FamilyMember;
import by.magofrays.entity.Invitation;
import by.magofrays.entity.Member;
import by.magofrays.entity.SuperRole;
import by.magofrays.exception.BusinessException;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.repository.FamilyMemberRepository;
import by.magofrays.repository.FamilyRepository;
import by.magofrays.repository.InvitationRepository;
import by.magofrays.repository.MemberRepository;
import by.magofrays.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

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
    public List<ReadFamilyMemberDto> getFamilyMembers(UUID familyId, UUID memberId) {
        accessService.requireAccess(familyId, memberId, Access.SHOW_MEMBERS);
        return familyMemberRepository.findByFamily_Id(familyId).stream().map(memberMapper::toDto).toList();
    }

    @Transactional
    public Invitation createInvitation(CreateInvitationRequest request, UUID memberId) {
        var family = requireFamilyForUpdate(request.familyId());
        var creator = accessService.requireAccess(family, memberId, Access.GENERATE_INVITE_LINK);
        var invitation = invitationRepository.findById(family.getId()).orElseGet(Invitation::new);
        invitation.setFamilyId(family.getId());
        invitation.setInvitationCode(RandomStringUtils.secure().nextAlphanumeric(8));
        invitation.setNumMembers(request.numMembers());
        invitation.setExpiresAt(request.expiresAt());
        notificationService.sendNotificationFamily("create-invitation",
                "%s создал код-приглашение".formatted(creator.getMember().getUsername()),
                getClass().getName(), family, memberId);
        return invitationRepository.save(invitation);
    }

    @Scheduled(fixedDelay = 2, timeUnit = TimeUnit.HOURS)
    @Transactional
    public void cleanExpiredInvitations() {
        var now = LocalDateTime.now();
        for (var expired : invitationRepository.findAllByExpiresAtLessThanEqualOrderByFamilyId(now)) {
            var family = familyRepository.findForUpdate(expired.getFamilyId());
            if (family.isPresent()
                    && invitationRepository.deleteByInvitationCodeAndExpiresAtLessThanEqual(
                            expired.getInvitationCode(), now) > 0) {
                notificationService.sendNotificationFamily("delete-invitation", "Код приглашения в семью истёк",
                        getClass().getName(), family.get(), null);
            }
        }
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
        if (invitation.getNumMembers() == 1) {
            invitationRepository.delete(invitation);
        } else {
            invitation.setNumMembers(invitation.getNumMembers() - 1);
        }
        notificationService.sendNotificationFamily("invite-member",
                "%s вступил в семью по коду-приглашению".formatted(member.getUsername()),
                getClass().getName(), family, memberId);
        return memberMapper.toDto(familyMember);
    }

    @Transactional
    public ReadFamilyMemberDto createFamily(String familyName, UUID memberId) {
        var owner = requireMember(memberId);
        if (owner.getFamilyMembers().size() >= userProperties.getMaxFamilies()
                && owner.getSuperRole() == SuperRole.USER) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Пользователь не может создать более " + userProperties.getMaxFamilies() + " семей!");
        }
        ensureNameAvailable(familyName, memberId);
        var family = familyRepository.save(Family.builder().familyName(familyName).createdBy(owner).build());
        var roles = roleService.createBaseRoles(family);
        var ownerFamilyMember = addMemberToFamily(family, owner);
        ownerFamilyMember.addRole(roles.getFirst());
        roles.getFirst().addFamilyMember(ownerFamilyMember);
        notificationService.sendNotificationFamily("create-family", "Семья была создана",
                getClass().getName(), family, null);
        return memberMapper.toDto(ownerFamilyMember);
    }

    @Transactional
    public ReadFamilyMemberDto updateFamily(CreateUpdateFamilyRequest request, UUID memberId) {
        var family = requireFamilyForUpdate(request.familyId());
        var familyMember = accessService.requireAccess(family, memberId, Access.RENAME_FAMILY);
        if (!family.getFamilyName().equals(request.familyName())) {
            ensureNameAvailable(request.familyName(), family.getCreatedBy().getId());
            family.setFamilyName(request.familyName());
        }
        return memberMapper.toDto(familyMember);
    }

    @Transactional
    public void deleteFamily(UUID familyId, UUID memberId) {
        var family = requireFamilyForUpdate(familyId);
        if (!family.getCreatedBy().getId().equals(memberId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Удалить семью может только её владелец");
        }
        family.getMembers().forEach(member -> accessService.evictAccesses(familyId, member.getMember().getId()));
        familyRepository.deleteWithDependents(familyId);
    }

    private FamilyMember addMemberToFamily(Family family, Member member) {
        var familyMember = FamilyMember.builder().family(family).member(member).build();
        var role = roleRepository.findByNameAndFamily_Id(familyProperties.getUserRoleName(), family.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                        "Отсутствует основная роль: " + familyProperties.getUserRoleName()));
        familyMember.addRole(role);
        member.getFamilyMembers().add(familyMember);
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
        if (familyRepository.existsByCreatedBy_IdAndFamilyName(creatorId, familyName)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Семья с таким названием уже существует");
        }
    }

    private BusinessException invitationNotFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "Код приглашения не существует или срок его действия истёк");
    }
}
