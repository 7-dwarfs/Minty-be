package sevendwarfs.minty.minty.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class NotificationHeartbeatScheduler {

    private final NotificationService notificationService;

    @Scheduled(fixedDelay = 25_000)
    public void sendHeartbeats() {
        notificationService.sendHeartbeats();
    }
}
