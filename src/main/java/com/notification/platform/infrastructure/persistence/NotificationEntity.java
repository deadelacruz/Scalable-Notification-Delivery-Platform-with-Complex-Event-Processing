package com.notification.platform.infrastructure.persistence;

import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationEntity {
    
    @Id
    private UUID id;
    
    @Column(nullable = false)
    private String userId;
    
    @Column(nullable = false)
    private String country;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Channel channel;
    
    @Column(nullable = false, length = 1000)
    private String message;
    
    @Column(nullable = false)
    private Instant scheduleAt;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;
    
    @Column(nullable = false)
    private Instant createdAt;
    
    @Column(nullable = false)
    private Instant updatedAt;
    
    private Integer retryCount;
    
    @Column(length = 500)
    private String failureReason;
    
    public static NotificationEntity fromDomain(Notification notification) {
        return NotificationEntity.builder()
                .id(notification.getId())
                .userId(notification.getUserId())
                .country(notification.getCountry())
                .channel(notification.getChannel())
                .message(notification.getMessage())
                .scheduleAt(notification.getScheduleAt())
                .status(notification.getStatus())
                .createdAt(notification.getCreatedAt())
                .updatedAt(notification.getUpdatedAt())
                .retryCount(notification.getRetryCount())
                .failureReason(notification.getFailureReason())
                .build();
    }
    
    public Notification toDomain() {
        return Notification.builder()
                .id(this.id)
                .userId(this.userId)
                .country(this.country)
                .channel(this.channel)
                .message(this.message)
                .scheduleAt(this.scheduleAt)
                .status(this.status)
                .createdAt(this.createdAt)
                .updatedAt(this.updatedAt)
                .retryCount(this.retryCount)
                .failureReason(this.failureReason)
                .build();
    }
}

