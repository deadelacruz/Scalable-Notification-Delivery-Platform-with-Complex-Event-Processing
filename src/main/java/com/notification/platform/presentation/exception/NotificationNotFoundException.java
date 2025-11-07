package com.notification.platform.presentation.exception;

import java.util.UUID;

/**
 * Exception thrown when a notification is not found.
 * 
 * This provides a more specific exception than generic RuntimeException
 * for better error handling and API responses.
 */
public class NotificationNotFoundException extends NotificationPlatformException {
    
    public NotificationNotFoundException(UUID notificationId) {
        super(String.format("Notification not found: %s", notificationId));
    }
}

