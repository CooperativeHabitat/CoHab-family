package by.magofrays.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class JwtIssuer {
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    public Jwt issue(MemberPrincipal principal) {
        var now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        var expiresAt = now.plus(properties.getExpiresAt());
        var authorities = principal.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        var scopes = authorities.contains(GlobalAuthorities.VERIFIED_USER)
                ? Stream.concat(Stream.of(GlobalAuthorities.LEGACY_USER), authorities.stream()).distinct().toList()
                : authorities;
        var claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .subject(principal.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("username", principal.getUsername())
                .claim("scope", scopes)
                .build();
        return encoder.encode(JwtEncoderParameters.from(claims));
    }
}
