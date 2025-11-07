package com.notification.platform.domain.service;

import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository {
    Notification save(Notification notification);
    Optional<Notification> findById(UUID id);
    List<Notification> findByUserIdAndChannel(String userId, String channel, Instant since);
    List<Notification> findByStatus(NotificationStatus status);
    List<Notification> findScheduledNotifications(Instant before);
    List<Notification> findByUserIdAndMessage(String userId, String message, Instant since);
}

