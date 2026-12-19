package by.magofrays.service;

import by.magofrays.dto.response.NotificationMessage;
import by.magofrays.entity.Family;
import by.magofrays.entity.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final KafkaTemplate<String, NotificationMessage> kafka;

    public void sendNotificationTask(NotificationMessage.Content content, Task task, UUID excluded) {
        var prefix = "Задача " + task.getTaskName() + ":\n";
        Stream.of(task.getCreatedBy().getMember().getId(), task.getIssuedTo().getMember().getId())
                .distinct()
                .filter(recipient -> !recipient.equals(excluded))
                .forEach(recipient -> send(content.to(recipient, prefix)));
    }

    public void sendNotificationFamily(NotificationMessage.Content content, Family family, UUID excluded) {
        var prefix = "Семья " + family.getFamilyName() + ":\n";
        for (var member : family.getMembers()) {
            var recipient = member.getMember().getId();
            if (!recipient.equals(excluded)) {
                send(content.to(recipient, prefix));
            }
        }
    }

    private void send(NotificationMessage notification) {
        log.info("Sending notification to recipient: {}", notification.recipient());
        kafka.sendDefault(notification.key(), notification);
    }
}
