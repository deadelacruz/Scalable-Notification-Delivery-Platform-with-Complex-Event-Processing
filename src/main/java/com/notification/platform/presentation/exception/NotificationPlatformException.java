package com.notification.platform.presentation.exception;

/**
 * Base exception for all notification platform exceptions.
 * 
 * This provides a common base class for all custom exceptions in the platform,
 * allowing for consistent error handling and messaging.
 */
public class NotificationPlatformException extends RuntimeException {
    
    public NotificationPlatformException(String message) {
        super(message);
    }
    
    public NotificationPlatformException(String message, Throwable cause) {
        super(message, cause);
    }
}

