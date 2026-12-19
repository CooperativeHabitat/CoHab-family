package by.magofrays.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentMember {
    private CurrentMember() {
    }

    public static MemberAuthenticationToken token() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof MemberAuthenticationToken memberToken && memberToken.isAuthenticated()) {
            return memberToken;
        }
        throw new AuthenticationCredentialsNotFoundException("Требуется access-токен CoHab");
    }

    public static MemberPrincipal principal() {
        return token().getPrincipal();
    }
}
