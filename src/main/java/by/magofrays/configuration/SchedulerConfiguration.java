package by.magofrays.configuration;

import by.magofrays.security.AuthTokenService;
import by.magofrays.service.InvitationCleanupService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.concurrent.TimeUnit;

@Configuration(proxyBeanMethods = false)
@EnableAsync
@EnableScheduling
@RequiredArgsConstructor
public class SchedulerConfiguration {
    private final InvitationCleanupService invitations;
    private final AuthTokenService tokens;

    @Scheduled(fixedDelay = 2, timeUnit = TimeUnit.HOURS)
    public void cleanExpiredInvitations() {
        invitations.cleanExpiredInvitations();
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.DAYS)
    public void cleanExpiredRefreshSessions() {
        tokens.deleteExpiredSessions();
    }
}
