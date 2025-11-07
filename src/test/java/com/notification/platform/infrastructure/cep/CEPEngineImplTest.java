package com.notification.platform.infrastructure.cep;

import com.notification.platform.domain.model.*;
import com.notification.platform.domain.service.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CEPEngineImplTest {
    
    @Mock
    private NotificationRepository notificationRepository;
    
    private CEPEngineImpl cepEngine;
    
    @BeforeEach
    void setUp() {
        cepEngine = new CEPEngineImpl(notificationRepository);
    }
    
    @Test
    void testRateLimitRule_ShouldDrop_WhenExceedsLimit() {
        // Given
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Test message", Instant.now()
        );
        
        List<Notification> existingNotifications = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            existingNotifications.add(Notification.create(
                    "user123", "USA", Channel.EMAIL, "Message " + i, Instant.now()
            ));
        }
        
        when(notificationRepository.findByUserIdAndChannel(
                eq("user123"), eq("EMAIL"), any(Instant.class)))
                .thenReturn(existingNotifications);
        
        CEPRule rateLimitRule = CEPRule.builder()
                .id("rate-limit-rule")
                .enabled(true)
                .type(CEPRule.RuleType.RATE_LIMIT)
                .condition("count(channel, window: 1h) > 3")
                .action("DROP")
                .build();
        
        // When
        CEPResult result = cepEngine.evaluate(notification, List.of(rateLimitRule));
        
        // Then
        assertThat(result.isShouldProcess()).isFalse();
        assertThat(result.getAction()).isEqualTo("DROP");
        assertThat(result.getReason()).contains("Rate limit exceeded");
    }
    
    @Test
    void testRateLimitRule_ShouldProcess_WhenUnderLimit() {
        // Given
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Test message", Instant.now()
        );
        
        when(notificationRepository.findByUserIdAndChannel(
                eq("user123"), eq("EMAIL"), any(Instant.class)))
                .thenReturn(List.of());
        
        CEPRule rateLimitRule = CEPRule.builder()
                .id("rate-limit-rule")
                .enabled(true)
                .type(CEPRule.RuleType.RATE_LIMIT)
                .condition("count(channel, window: 1h) > 3")
                .action("DROP")
                .build();
        
        // When
        CEPResult result = cepEngine.evaluate(notification, List.of(rateLimitRule));
        
        // Then
        assertThat(result.isShouldProcess()).isTrue();
        assertThat(result.getAction()).isEqualTo("PROCESS");
    }
    
    @Test
    void testDeduplicationRule_ShouldDrop_WhenDuplicateExists() {
        // Given
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Duplicate message", Instant.now()
        );
        
        Notification duplicate = Notification.create(
                "user123", "USA", Channel.EMAIL, "Duplicate message", Instant.now().minusSeconds(60)
        );
        
        when(notificationRepository.findByUserIdAndMessage(
                eq("user123"), eq("Duplicate message"), any(Instant.class)))
                .thenReturn(List.of(duplicate));
        
        CEPRule dedupRule = CEPRule.builder()
                .id("deduplication-rule")
                .enabled(true)
                .type(CEPRule.RuleType.DEDUPLICATION)
                .condition("dup(message, window: 5m)")
                .action("DROP")
                .build();
        
        // When
        CEPResult result = cepEngine.evaluate(notification, List.of(dedupRule));
        
        // Then
        assertThat(result.isShouldProcess()).isFalse();
        assertThat(result.getAction()).isEqualTo("DROP");
        assertThat(result.getReason()).contains("Duplicate message");
    }
    
    @Test
    void testDeduplicationRule_ShouldProcess_WhenNoDuplicate() {
        // Given
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Unique message", Instant.now()
        );
        
        when(notificationRepository.findByUserIdAndMessage(
                eq("user123"), eq("Unique message"), any(Instant.class)))
                .thenReturn(List.of());
        
        CEPRule dedupRule = CEPRule.builder()
                .id("deduplication-rule")
                .enabled(true)
                .type(CEPRule.RuleType.DEDUPLICATION)
                .condition("dup(message, window: 5m)")
                .action("DROP")
                .build();
        
        // When
        CEPResult result = cepEngine.evaluate(notification, List.of(dedupRule));
        
        // Then
        assertThat(result.isShouldProcess()).isTrue();
        assertThat(result.getAction()).isEqualTo("PROCESS");
    }
    
    @Test
    void testMultipleRules_ShouldProcess_WhenAllRulesPass() {
        // Given
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Test message", Instant.now()
        );
        
        when(notificationRepository.findByUserIdAndChannel(anyString(), anyString(), any()))
                .thenReturn(List.of());
        when(notificationRepository.findByUserIdAndMessage(anyString(), anyString(), any()))
                .thenReturn(List.of());
        
        CEPRule rateLimitRule = CEPRule.builder()
                .id("rate-limit-rule")
                .enabled(true)
                .type(CEPRule.RuleType.RATE_LIMIT)
                .action("DROP")
                .build();
        
        CEPRule dedupRule = CEPRule.builder()
                .id("deduplication-rule")
                .enabled(true)
                .type(CEPRule.RuleType.DEDUPLICATION)
                .action("DROP")
                .build();
        
        // When
        CEPResult result = cepEngine.evaluate(notification, List.of(rateLimitRule, dedupRule));
        
        // Then
        assertThat(result.isShouldProcess()).isTrue();
    }
}

