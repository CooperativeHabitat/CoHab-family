package ru.leti.wise.task.gateway.configuration.security.converters;

import by.magofrays.dto.response.MemberDto;
import by.magofrays.security.MemberPrincipal;
import by.magofrays.security.converters.JwtConverterDecoder;
import by.magofrays.security.converters.JwtIssuerException;
import by.magofrays.security.properties.OAuth2IssuerProperties;
import by.magofrays.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class GoogleJwtConverterDecoder implements JwtConverterDecoder {

    private final MemberService memberService;
    private final OAuth2IssuerProperties oAuth2Properties;

    @Override
    public boolean match(String issuer) {
        return issuer != null && issuer.equals(oAuth2Properties.googleIssuer());
    }


    @Override
    public MemberPrincipal convert(Jwt jwt) {
        var iss = jwt.getIssuer();
        if (iss == null) {
            throw new JwtIssuerException("Отсутствует Issuer claim");
        }
        var issStr = iss.toExternalForm();
        if (issStr.equals(oAuth2Properties.googleIssuer())) {
            var email = jwt.getClaimAsString("email");

            MemberDto memberDto;
            try {
                 memberDto = memberService.findByUsername(email);
            } catch (StatusRuntimeException e) {
                if (!e.getStatus().getCode().equals(Status.NOT_FOUND.getCode())) {
                    throw e;
                }
                profile = signUpProfile(jwt);
            }
            var role = profile.getProfileRole().name();
            var id = profile.getId();
            var grantedAuthorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
            return new MemberPrincipal(id, email, role, grantedAuthorities);
        }
        throw new JwtIssuerException("JWT issuer не является Google");
    }

    public JwtDecoder decoder() {
        return JwtDecoders.fromIssuerLocation(oAuth2Properties.googleIssuer());
    }

    public Profile signUpProfile(Jwt jwt) {
        var email = jwt.getClaimAsString("email");
        var firstName = jwt.getClaimAsString("given_name");
        var lastName = jwt.getClaimAsString("family_name");
        if (email == null || firstName == null || lastName == null) {
            throw new JwtIssuerException(
                    "Токен идентификации не содержит основных 'claim' для создания нового пользователя"
            );
        }
        var builder = ProfileOuterClass.Profile.newBuilder();
        builder.setEmail(email);
        builder.setFirstName(firstName);
        builder.setLastName(lastName);
        builder.setProfileRole(ProfileOuterClass.Role.USER);
        var grpcResponse = profileGrpcService.signUp(builder.build(), true);
        return profileMapper.toProfile(grpcResponse);
    }
}