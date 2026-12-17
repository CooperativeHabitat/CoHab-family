package by.magofrays.security;

import by.magofrays.entity.SuperRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtToPrincipalMapper {

    public MemberPrincipal convert(DecodedJWT jwt) {
        return MemberPrincipal.builder()
                .id(UUID.fromString(jwt.getSubject()))
                .username(jwt.getClaim("username").asString())
                .superRole(SuperRole.valueOf(jwt.getClaim("scope").asList(String.class).getFirst())).build();
    }

}
