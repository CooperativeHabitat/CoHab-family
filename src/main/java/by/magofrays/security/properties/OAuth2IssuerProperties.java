package by.magofrays.security.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

@ConfigurationProperties("app.oauth2.trusted-issuers")
public record OAuth2IssuerProperties(
        String googleIssuer,
        String googleClientId,
        String googleClientSecret,
        String googleRedirectUri,
        URI googleTokenUri
) {
}
