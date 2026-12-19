package by.magofrays.security.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

@ConfigurationProperties("app.oauth2.google")
public record GoogleOAuthProperties(
        String issuer,
        String clientId,
        String clientSecret,
        String redirectUri,
        URI tokenUri
) {
}
