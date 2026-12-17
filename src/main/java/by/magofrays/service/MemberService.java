package by.magofrays.service;

import by.magofrays.dto.request.UpdatePersonalInfoRequest;
import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.dto.request.RegistrationRequest;
import by.magofrays.entity.Member;
import by.magofrays.entity.PersonalInfo;
import by.magofrays.entity.SuperRole;
import by.magofrays.exception.BusinessException;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.repository.MemberRepository;
import by.magofrays.repository.PersonalInfoRepository;
import by.magofrays.security.MemberPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;


@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {
    private final MemberMapper memberMapper;
    private final MemberRepository memberRepository;
    private final PersonalInfoRepository personalInfoRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public MemberPrincipal register(RegistrationRequest registrationRequest) {
        log.info("Creating new member");
        Member member = memberMapper.toEntity(registrationRequest);
        member.setPassword(passwordEncoder.encode(registrationRequest.password()));
        member.setSuperRole(SuperRole.USER);
        PersonalInfo personalInfo = memberMapper.mapPersonalInfo(registrationRequest);
        member = memberRepository.save(member);
        savePersonalInfo(member, personalInfo);
        return new MemberPrincipal(member);
    }

    @Transactional
    public MemberPrincipal getOrCreateGoogleMember(String subject, String email, String firstName, String lastName) {
        var existing = memberRepository.findByGoogleSubject(subject);
        if (existing.isPresent()) {
            return new MemberPrincipal(existing.get());
        }
        int inserted = memberRepository.insertGoogleMember("google-" + UUID.randomUUID(), email, subject,
                SuperRole.USER.ordinal());
        var member = memberRepository.findByGoogleSubject(subject).orElseThrow();
        if (inserted > 0) {
            savePersonalInfo(member, PersonalInfo.builder()
                    .firstname(firstName == null ? "" : firstName)
                    .lastname(lastName == null ? "" : lastName)
                    .build());
        }
        return new MemberPrincipal(member);
    }

    @Transactional
    public List<ReadFamilyMemberDto> getFamilyMembers(UUID memberId) {
        var member = memberRepository
                .findById(memberId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Пользователь с id: " + memberId + " не существует."));
        return member.getFamilyMembers().stream().map(memberMapper::toDto).toList();
    }


    @Transactional(readOnly = true)
    public boolean memberHasFamily(UUID memberID) {
        return !memberRepository
                .findById(memberID)
                .map(Member::getFamilyMembers).map(List::isEmpty)
                .orElseThrow(() ->
                        new BusinessException(HttpStatus.NOT_FOUND,
                                "Пользователь с id: " + memberID + " не существует."));
    }

    @Transactional(readOnly = true)
    public ReadMemberDto getMember(UUID memberId) {
        return memberMapper.toDto(requireMember(memberId));
    }

    @Transactional
    public ReadMemberDto updatePersonalInfo(UUID memberId, UpdatePersonalInfoRequest personalInfoRequest) {
        var member = requireMember(memberId);
        if (!member.getUsername().equals(personalInfoRequest.username())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Можно изменять только свой профиль");
        }
        var personalInfo = member.getPersonalInfo();
        if (personalInfo == null) {
            personalInfo = new PersonalInfo();
        }
        personalInfo.setBirthDate(personalInfoRequest.birthDate());
        personalInfo.setFirstname(personalInfoRequest.firstname());
        personalInfo.setLastname(personalInfoRequest.lastname());
        savePersonalInfo(member, personalInfo);
        return memberMapper.toDto(member);
    }

    private Member requireMember(UUID memberId) {
        return memberRepository.findById(memberId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                "Пользователь с id: " + memberId + " не существует."));
    }

    private void savePersonalInfo(Member member, PersonalInfo personalInfo) {
        personalInfo.setMember(member);
        personalInfoRepository.save(personalInfo);
        member.setPersonalInfo(personalInfo);
    }
}
