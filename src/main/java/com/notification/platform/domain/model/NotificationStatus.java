package com.notification.platform.domain.model;

public enum NotificationStatus {
    QUEUED,
    PROCESSING,
    SENT,
    FAILED,
    RETRYING,
    DROPPED,
    DELAYED
}

