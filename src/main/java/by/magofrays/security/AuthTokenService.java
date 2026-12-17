package by.magofrays.security;

import by.magofrays.dto.response.LoginResponse;
import by.magofrays.entity.RefreshSession;
import by.magofrays.exception.BusinessException;
import by.magofrays.repository.MemberRepository;
import by.magofrays.repository.RefreshSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthTokenService {
    private static final int TOKEN_BYTES = 32;
    private static final int ENCODED_TOKEN_LENGTH = 43;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtIssuer jwtIssuer;
    private final JwtProperties properties;
    private final RefreshSessionRepository sessions;
    private final MemberRepository members;

    @Transactional
    public LoginResponse issue(MemberPrincipal principal) {
        String refreshToken = generateRefreshToken();
        sessions.save(new RefreshSession(principal.getId(), hash(refreshToken),
                Instant.now().plus(properties.getRefreshTtl())));
        return tokenPair(principal, refreshToken);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoginResponse refresh(String refreshToken) {
        if (refreshToken.length() != ENCODED_TOKEN_LENGTH) {
            throw invalidRefreshToken();
        }
        var session = sessions.findByTokenHash(hash(refreshToken)).orElseThrow(this::invalidRefreshToken);
        if (!session.getExpiresAt().isAfter(Instant.now())) {
            throw invalidRefreshToken();
        }
        var principal = members.findById(session.getMemberId()).map(MemberPrincipal::new)
                .orElseThrow(this::invalidRefreshToken);

        String nextRefreshToken = generateRefreshToken();
        session.rotateTo(hash(nextRefreshToken));
        return tokenPair(principal, nextRefreshToken);
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.DAYS)
    @Transactional
    public void deleteExpiredSessions() {
        sessions.deleteExpired(Instant.now());
    }

    private LoginResponse tokenPair(MemberPrincipal principal, String refreshToken) {
        var accessToken = jwtIssuer.issue(principal);
        return LoginResponse.builder()
                .token(accessToken.getTokenValue())
                .refreshToken(refreshToken)
                .expiresAt(accessToken.getExpiresAt().toString())
                .build();
    }

    private String generateRefreshToken() {
        var bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 недоступен", ex);
        }
    }

    private BusinessException invalidRefreshToken() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "Refresh-токен недействителен");
    }
}
