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
        if (jwt.getClaims().get("scope") instanceof String scope) {
            return Arrays.stream(scope.split(" +")).filter(value -> !value.isBlank()).toList();
        }
        var values = jwt.getClaimAsStringList("scope");
        return values == null ? List.of() : values;
    }
}
