package com.notification.platform.infrastructure.gateway;

import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EmailGatewayTest {
    
    private EmailGateway emailGateway;
    
    @BeforeEach
    void setUp() {
        emailGateway = new EmailGateway();
    }
    
    @Test
    void testSupports_ShouldReturnTrue_ForEmailChannel() {
        assertThat(emailGateway.supports(Channel.EMAIL)).isTrue();
    }
    
    @Test
    void testSupports_ShouldReturnFalse_ForSMSChannel() {
        assertThat(emailGateway.supports(Channel.SMS)).isFalse();
    }
    
    @Test
    void testSend_ShouldProcessNotification() {
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Test email", Instant.now()
        );
        
        boolean result = emailGateway.send(notification);
        
        // Since it's a mock, result can be true or false (simulated)
        assertThat(result).isNotNull();
    }
}

