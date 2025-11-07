package com.notification.platform.infrastructure.worker;

import com.notification.platform.application.service.NotificationQueueService;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;
import com.notification.platform.domain.service.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Processes scheduled notifications that are ready to be sent
 * Uses streams to filter and process notifications
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledNotificationProcessor {
    
    private final NotificationRepository repository;
    private final NotificationQueueService queueService;
    
    /**
     * Periodically scans for deferred notifications whose {@code scheduleAt} timestamp has elapsed and requeues
     * them. This method is triggered by {@link NotificationWorker}'s scheduled executor and works hand-in-hand with
     * the main worker loop so that deferred notifications re-enter the pipeline exactly once when their window opens.
     */
    public void processScheduledNotifications() {
        Instant now = Instant.now();
        List<Notification> scheduled = repository.findScheduledNotifications(now);
        
        if (!scheduled.isEmpty()) {
            log.debug("Found {} scheduled notifications ready to process", scheduled.size());
            
            // Use streams to filter and enqueue scheduled notifications
            scheduled.stream()
                    .filter(n -> n.getScheduleAt().isBefore(now) || n.getScheduleAt().equals(now))
                    .filter(n -> n.getStatus() == NotificationStatus.QUEUED || 
                                n.getStatus() == NotificationStatus.DELAYED)
                    .forEach(notification -> {
                        notification.setStatus(NotificationStatus.QUEUED);
                        repository.save(notification);
                        queueService.enqueue(notification);
                        log.debug("Enqueued scheduled notification: {}", notification.getId());
                    });
        }
    }
}

