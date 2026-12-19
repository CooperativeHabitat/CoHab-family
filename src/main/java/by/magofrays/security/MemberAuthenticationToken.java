package by.magofrays.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

public final class MemberAuthenticationToken extends AbstractAuthenticationToken {
    private final MemberPrincipal principal;
    private final Jwt jwt;

    MemberAuthenticationToken(MemberPrincipal principal, Jwt jwt) {
        super(principal.getAuthorities());
        this.principal = principal;
        this.jwt = jwt;
        setAuthenticated(true);
    }

    @Override
    public MemberPrincipal getPrincipal() {
        return principal;
    }

    @Override
    public Jwt getCredentials() {
        return jwt;
    }

    public static MemberPrincipal requirePrincipal(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof MemberPrincipal member) {
            return member;
        }
        throw new AuthenticationCredentialsNotFoundException("Требуется аутентифицированный пользователь CoHab");
    }
}
