package by.magofrays.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.Instant;
import java.util.UUID;

public record NotificationMessage(@JsonIgnore String key, String message, String from, UUID recipient,
                                  Instant createdAt) {
    public record Content(String key, String message, String from) {
        public NotificationMessage to(UUID recipient, String prefix) {
            return new NotificationMessage(key, prefix + message, from, recipient, Instant.now());
        }
    }
}
