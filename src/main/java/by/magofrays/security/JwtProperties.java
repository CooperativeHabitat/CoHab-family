package by.magofrays.security;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.convert.DurationUnit;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import org.springframework.core.io.Resource;
import java.time.Duration;
import java.time.temporal.ChronoUnit;

@Component
@Data
@Validated
@ConfigurationProperties("security.jwt")
public class JwtProperties {
    private Resource privateKey;
    private Resource publicKey;
    @DurationUnit(ChronoUnit.SECONDS)
    private Duration expiresAt;
    @NotNull
    @DurationMin(seconds = 1)
    @DurationUnit(ChronoUnit.SECONDS)
    private Duration refreshTtl;
}
