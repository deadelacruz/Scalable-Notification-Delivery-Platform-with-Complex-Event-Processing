package com.notification.platform.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {
    private UUID id;
    private String userId;
    private String country;
    private Channel channel;
    private String message;
    private Instant scheduleAt;
    private NotificationStatus status;
    private Instant createdAt;
    private Instant updatedAt;
    private Integer retryCount;
    private String failureReason;
    
    public static Notification create(String userId, String country, Channel channel, 
                                     String message, Instant scheduleAt) {
        return Notification.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .country(country)
                .channel(channel)
                .message(message)
                .scheduleAt(scheduleAt != null ? scheduleAt : Instant.now())
                .status(NotificationStatus.QUEUED)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .retryCount(0)
                .build();
    }
    
    public void markAsProcessing() {
        this.status = NotificationStatus.PROCESSING;
        this.updatedAt = Instant.now();
    }
    
    public void markAsSent() {
        this.status = NotificationStatus.SENT;
        this.updatedAt = Instant.now();
    }
    
    public void markAsFailed(String reason) {
        this.status = NotificationStatus.FAILED;
        this.failureReason = reason;
        this.updatedAt = Instant.now();
    }
    
    public void markAsRetrying() {
        this.status = NotificationStatus.RETRYING;
        this.retryCount = (this.retryCount != null ? this.retryCount : 0) + 1;
        this.updatedAt = Instant.now();
    }
    
    public void markAsDropped(String reason) {
        this.status = NotificationStatus.DROPPED;
        this.failureReason = reason;
        this.updatedAt = Instant.now();
    }
    
    public void markAsDelayed() {
        this.status = NotificationStatus.DELAYED;
        this.updatedAt = Instant.now();
    }
}

