package by.magofrays.security;

import by.magofrays.exception.BusinessException;
import by.magofrays.security.properties.OAuth2IssuerProperties;
import by.magofrays.service.MemberService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class GoogleSignIn {
    private final OAuth2IssuerProperties properties;
    private final MemberService members;
    private final GoogleAuthorizationCodeClient authorizationCodes;
    private final JwtDecoder decoder;

    GoogleSignIn(OAuth2IssuerProperties properties, MemberService members,
                 GoogleAuthorizationCodeClient authorizationCodes) {
        this.properties = properties;
        this.members = members;
        this.authorizationCodes = authorizationCodes;
        this.decoder = new SupplierJwtDecoder(() -> JwtDecoders.fromIssuerLocation(properties.googleIssuer()));
    }

    public MemberPrincipal authenticate(String code) {
        var idToken = authorizationCodes.exchange(code);
        try {
            var jwt = decoder.decode(idToken);
            var email = jwt.getClaimAsString("email");
            if (jwt.getAudience() == null || !jwt.getAudience().contains(properties.googleClientId())
                    || jwt.getExpiresAt() == null || !StringUtils.hasText(jwt.getSubject())
                    || !StringUtils.hasText(email) || !Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"))) {
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "Некорректные поля токена Google");
            }
            return members.getOrCreateGoogleMember(jwt.getSubject(), email, jwt.getClaimAsString("given_name"),
                    jwt.getClaimAsString("family_name"));
        } catch (BadJwtException | IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Некорректный токен Google");
        } catch (JwtException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Не удалось проверить токен Google");
        }
    }
}
