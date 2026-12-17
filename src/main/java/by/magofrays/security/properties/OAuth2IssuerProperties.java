package by.magofrays.security.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.oauth2.trusted-issuers")
public record OAuth2IssuerProperties(
        String googleIssuer,
        String vkIssuer
) {
}