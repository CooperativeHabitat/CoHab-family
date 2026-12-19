package by.magofrays.service;

import by.magofrays.dto.request.UpdatePersonalInfoRequest;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.entity.ExternalIdentity;
import by.magofrays.entity.IdentityProvider;
import by.magofrays.entity.Member;
import by.magofrays.entity.PersonalInfo;
import by.magofrays.exception.BusinessException;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.repository.ExternalIdentityRepository;
import by.magofrays.repository.GlobalAuthorityRepository;
import by.magofrays.repository.MemberRepository;
import by.magofrays.repository.PersonalInfoRepository;
import by.magofrays.security.MemberPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static by.magofrays.security.GlobalAuthorities.VERIFIED_USER;

@Service
@RequiredArgsConstructor
public class PersonalInfoService {
    private final PersonalInfoRepository profiles;
    private final ExternalIdentityRepository identities;
    private final MemberRepository members;
    private final GlobalAuthorityRepository authorities;
    private final MemberMapper memberMapper;
    private final JdbcClient jdbc;

    @Transactional
    public MemberPrincipal resolveExternalAccount(IdentityProvider provider, String subject, PersonalInfo profile) {
        // Serialize the first sign-in for this provider account across application instances.
        jdbc.sql("select pg_advisory_xact_lock(hashtextextended(:account, 0))")
                .param("account", provider.name() + ':' + subject).query((rs, row) -> true).single();
        var existing = identities.findByProviderAndSubject(provider, subject);
        if (existing.isPresent()) {
            var storedProfile = existing.get().getPersonalInfo();
            storedProfile.setEmail(profile.getEmail());
            return new MemberPrincipal(storedProfile.getMember());
        }

        var member = Member.builder().username(provider.name().toLowerCase(java.util.Locale.ROOT) + '-' + UUID.randomUUID())
                .build();
        member.getGlobalAuthorities().add(authorities.findByName(VERIFIED_USER).orElseThrow());
        members.save(member);
        save(member, profile);
        identities.save(new ExternalIdentity(profile, provider, subject));
        return new MemberPrincipal(member);
    }

    @Transactional
    public ReadMemberDto updatePersonalInfo(UUID memberId, UpdatePersonalInfoRequest request) {
        var member = members.findProfileWithAuthorities(memberId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        if (!member.getUsername().equals(request.username())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Можно изменять только свой профиль");
        }
        var profile = member.getPersonalInfo();
        if (profile == null) {
            profile = new PersonalInfo();
        }
        profile.setBirthDate(request.birthDate());
        profile.setFirstname(request.firstname());
        profile.setLastname(request.lastname());
        save(member, profile);
        return memberMapper.toDto(member);
    }

    @Transactional
    public void save(Member member, PersonalInfo profile) {
        profile.setMember(member);
        profiles.save(profile);
        member.setPersonalInfo(profile);
    }
}
