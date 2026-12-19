package by.magofrays.security;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Component
@Data
@Validated
@ConfigurationProperties("security.jwt")
public class JwtProperties {
    private Resource privateKey;
    private Resource publicKey;
    private Duration expiresAt;
    @NotNull
    @DurationMin(seconds = 1)
    private Duration refreshTtl;
}
