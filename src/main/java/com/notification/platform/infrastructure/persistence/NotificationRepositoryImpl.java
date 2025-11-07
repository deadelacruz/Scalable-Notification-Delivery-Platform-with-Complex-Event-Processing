package com.notification.platform.infrastructure.persistence;

import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;
import com.notification.platform.domain.service.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class NotificationRepositoryImpl implements NotificationRepository {
    
    private final NotificationJpaRepository jpaRepository;
    
    @Override
    public Notification save(Notification notification) {
        NotificationEntity entity = NotificationEntity.fromDomain(notification);
        NotificationEntity saved = jpaRepository.save(entity);
        return saved.toDomain();
    }
    
    @Override
    public Optional<Notification> findById(UUID id) {
        return jpaRepository.findById(id)
                .map(NotificationEntity::toDomain);
    }
    
    @Override
    public List<Notification> findByUserIdAndChannel(String userId, String channel, Instant since) {
        return jpaRepository.findByUserIdAndChannel(userId, channel, since).stream()
                .map(NotificationEntity::toDomain)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<Notification> findByStatus(NotificationStatus status) {
        return jpaRepository.findByStatus(status).stream()
                .map(NotificationEntity::toDomain)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<Notification> findScheduledNotifications(Instant before) {
        return jpaRepository.findScheduledNotifications(before).stream()
                .map(NotificationEntity::toDomain)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<Notification> findByUserIdAndMessage(String userId, String message, Instant since) {
        return jpaRepository.findByUserIdAndMessage(userId, message, since).stream()
                .map(NotificationEntity::toDomain)
                .collect(Collectors.toList());
    }
}

