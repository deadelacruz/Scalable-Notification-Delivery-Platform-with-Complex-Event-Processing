package com.notification.platform.infrastructure.gateway;

import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.service.NotificationGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Mock SMS Gateway Implementation
 * Simulates SMS sending with random success/failure for testing
 */
@Slf4j
@Component
public class SMSGateway implements NotificationGateway {
    
    /**
     * Simulates dispatching an SMS message. Like the email gateway it returns a success flag so the processor can apply
     * retry semantics without coupling to the transport implementation.
     */
    @Override
    public boolean send(Notification notification) {
        log.info("Sending SMS notification {} to user {}", notification.getId(), notification.getUserId());
        log.info("SMS content: {}", notification.getMessage());
        
        // Simulate network delay
        try {
            Thread.sleep(150);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // Simulate 90% success rate (SMS typically has lower success rate)
        boolean success = Math.random() > 0.10;
        
        if (success) {
            log.info("SMS notification {} sent successfully", notification.getId());
        } else {
            log.warn("SMS notification {} failed (simulated)", notification.getId());
        }
        
        return success;
    }
    
    @Override
    public boolean supports(Channel channel) {
        return channel == Channel.SMS;
    }
}

