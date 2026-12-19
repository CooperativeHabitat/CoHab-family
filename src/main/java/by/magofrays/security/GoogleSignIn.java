package by.magofrays.security;

import by.magofrays.exception.BusinessException;
import by.magofrays.security.properties.GoogleOAuthProperties;
import by.magofrays.entity.IdentityProvider;
import by.magofrays.entity.PersonalInfo;
import by.magofrays.service.PersonalInfoService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class GoogleSignIn implements ExternalSignIn {
    private final GoogleOAuthProperties properties;
    private final PersonalInfoService profiles;
    private final GoogleAuthorizationCodeClient authorizationCodes;
    private final JwtDecoder decoder;

    GoogleSignIn(GoogleOAuthProperties properties, PersonalInfoService profiles,
                 GoogleAuthorizationCodeClient authorizationCodes) {
        this.properties = properties;
        this.profiles = profiles;
        this.authorizationCodes = authorizationCodes;
        this.decoder = new SupplierJwtDecoder(() -> JwtDecoders.fromIssuerLocation(properties.issuer()));
    }

    @Override
    public IdentityProvider provider() {
        return IdentityProvider.GOOGLE;
    }

    @Override
    public MemberPrincipal authenticate(String code) {
        var idToken = authorizationCodes.exchange(code);
        try {
            var jwt = decoder.decode(idToken);
            var email = jwt.getClaimAsString("email");
            if (jwt.getAudience() == null || !jwt.getAudience().contains(properties.clientId())
                    || jwt.getExpiresAt() == null || !StringUtils.hasText(jwt.getSubject())
                    || !StringUtils.hasText(email) || !Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"))) {
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "Некорректные поля токена Google");
            }
            return profiles.resolveExternalAccount(provider(), jwt.getSubject(), PersonalInfo.builder()
                    .email(email)
                    .firstname(jwt.getClaimAsString("given_name") == null ? "" : jwt.getClaimAsString("given_name"))
                    .lastname(jwt.getClaimAsString("family_name") == null ? "" : jwt.getClaimAsString("family_name"))
                    .build());
        } catch (BadJwtException | IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Некорректный токен Google");
        } catch (JwtException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Не удалось проверить токен Google");
        }
    }
}
