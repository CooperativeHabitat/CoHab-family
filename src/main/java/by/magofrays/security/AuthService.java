package by.magofrays.security;

import by.magofrays.dto.request.RegistrationRequest;
import by.magofrays.entity.IdentityProvider;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.repository.GlobalAuthorityRepository;
import by.magofrays.repository.MemberRepository;
import by.magofrays.service.PersonalInfoService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static by.magofrays.security.GlobalAuthorities.VERIFIED_USER;

@Service
public class AuthService implements UserDetailsService {
    private final MemberRepository members;
    private final GlobalAuthorityRepository authorities;
    private final MemberMapper mapper;
    private final PersonalInfoService profiles;
    private final PasswordEncoder passwords;
    private final Map<IdentityProvider, ExternalSignIn> providers;

    AuthService(MemberRepository members, GlobalAuthorityRepository authorities, MemberMapper mapper,
                PersonalInfoService profiles, PasswordEncoder passwords, List<ExternalSignIn> strategies) {
        this.members = members;
        this.authorities = authorities;
        this.mapper = mapper;
        this.profiles = profiles;
        this.passwords = passwords;
        this.providers = strategies.stream()
                .collect(Collectors.toUnmodifiableMap(ExternalSignIn::provider, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        return members.findByUsername(username)
                .filter(member -> member.getPassword() != null)
                .map(MemberPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Transactional
    public MemberPrincipal register(RegistrationRequest request) {
        var member = mapper.toEntity(request);
        member.setPassword(passwords.encode(request.password()));
        member.getGlobalAuthorities().add(authorities.findByName(VERIFIED_USER).orElseThrow());
        members.save(member);
        profiles.save(member, mapper.mapPersonalInfo(request));
        return new MemberPrincipal(member);
    }

    public MemberPrincipal signIn(IdentityProvider provider, String code) {
        return providers.get(provider).authenticate(code);
    }
}
