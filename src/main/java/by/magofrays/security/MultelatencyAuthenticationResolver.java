package by.magofrays.security;

import by.magofrays.security.converters.JwtUserCredentialsProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class MultelatencyAuthenticationResolver implements AuthenticationManagerResolver<String> {
    private final Map<String, AuthenticationManager> managers = new ConcurrentHashMap<>();
    private final JwtUserCredentialsProvider provider;

    @Override
    public AuthenticationManager resolve(String issuer) {
        return managers.computeIfAbsent(issuer, iss -> {
            var decoder = provider.getDecoder(iss);
            JwtAuthenticationProvider authProvider = new JwtAuthenticationProvider(decoder);
            var converter = provider.getConverter(iss);
            authProvider.setJwtAuthenticationConverter(converter);
            return authProvider::authenticate;
        });
    }

}
