package by.magofrays.security.converters;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class JwtIssuerException extends RuntimeException {
    private final String issuer;
}