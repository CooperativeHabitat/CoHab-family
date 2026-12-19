package by.magofrays.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.io.IOException;

@Configuration
@RequiredArgsConstructor
public class JwtConfiguration {
    private final JwtProperties jwtProperties;

    @Bean
    public JwtDecoder jwtInternalDecoder() throws IOException {
        try (var key = jwtProperties.getPublicKey().getInputStream()) {
            return NimbusJwtDecoder.withPublicKey(RsaKeyConverters.x509().convert(key)).build();
        }
    }

    @Bean
    public JwtEncoder jwtInternalEncoder() throws IOException {
        try (var publicKey = jwtProperties.getPublicKey().getInputStream();
             var privateKey = jwtProperties.getPrivateKey().getInputStream()) {
            return NimbusJwtEncoder.withKeyPair(RsaKeyConverters.x509().convert(publicKey),
                    RsaKeyConverters.pkcs8().convert(privateKey)).build();
        }
    }
}
