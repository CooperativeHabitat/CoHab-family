package by.magofrays.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
public class JwtToPrincipalMapper implements Converter<Jwt, MemberAuthenticationToken> {

    @Override
    public MemberAuthenticationToken convert(Jwt jwt) {
        try {
            var username = jwt.getClaimAsString("username");
            if (username == null || username.isBlank() || jwt.getExpiresAt() == null) {
                throw new InvalidBearerTokenException("Отсутствуют обязательные поля токена");
            }
            var principal = new MemberPrincipal(UUID.fromString(jwt.getSubject()), username, null, scopes(jwt));
            return new MemberAuthenticationToken(principal, jwt);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidBearerTokenException("Некорректные поля токена", ex);
        }
    }

    private List<String> scopes(Jwt jwt) {
        var rawScope = jwt.getClaims().get("scope");
        var values = rawScope instanceof String scope ? Arrays.asList(scope.split(" +"))
                : jwt.getClaimAsStringList("scope");
        if (values == null) {
            return List.of();
        }
        return values.stream().filter(value -> !value.isBlank()).map(value -> switch (value) {
            case GlobalAuthorities.LEGACY_USER -> GlobalAuthorities.VERIFIED_USER;
            case GlobalAuthorities.LEGACY_ADMIN -> GlobalAuthorities.ADMIN;
            default -> value;
        }).distinct().toList();
    }
}
