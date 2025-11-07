package com.notification.platform.infrastructure.gateway;

import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.service.NotificationGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Mock Email Gateway Implementation
 * Simulates email sending with random success/failure for testing
 */
@Slf4j
@Component
public class EmailGateway implements NotificationGateway {
    
    /**
     * Simulates dispatching an email. In a production setting this method would call an external provider. Returning a
     * boolean allows {@link com.notification.platform.application.service.NotificationProcessor} to decide between
     * recording success, retrying, or DLQ escalation.
     */
    @Override
    public boolean send(Notification notification) {
        log.info("Sending EMAIL notification {} to user {}", notification.getId(), notification.getUserId());
        log.info("Email content: {}", notification.getMessage());
        
        // Simulate network delay
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // Simulate 95% success rate
        boolean success = Math.random() > 0.05;
        
        if (success) {
            log.info("Email notification {} sent successfully", notification.getId());
        } else {
            log.warn("Email notification {} failed (simulated)", notification.getId());
        }
        
        return success;
    }
    
    @Override
    public boolean supports(Channel channel) {
        return channel == Channel.EMAIL;
    }
}

