package com.notification.platform.infrastructure.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Metrics Service for Observability
 * 
 * Purpose: Provides structured metrics collection using Micrometer
 * for monitoring notification processing, success rates, and system health.
 * 
 * Metrics exposed:
 * - Notification creation rate
 * - Notification processing time
 * - Success/failure rates by channel
 * - Retry counts
 * - Dead Letter Queue size
 * - CEP rule evaluation metrics
 * 
 * These metrics are exposed via Prometheus endpoint at /actuator/prometheus
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MetricsService {
    
    // Micrometer MeterRegistry for metric collection
    private final MeterRegistry meterRegistry;
    
    // Counter for total notifications created
    private Counter notificationsCreatedCounter;
    
    // Counter for notifications sent successfully
    private Counter notificationsSentCounter;
    
    // Counter for notifications failed
    private Counter notificationsFailedCounter;
    
    // Counter for notifications dropped by CEP rules
    private Counter notificationsDroppedCounter;
    
    // Counter for notifications delayed by CEP rules
    private Counter notificationsDelayedCounter;
    
    // Counter for notifications moved to Dead Letter Queue
    private Counter notificationsDLQCounter;
    
    // Timer for notification processing duration
    private Timer notificationProcessingTimer;
    
    // Counter for retry attempts
    private Counter retryAttemptsCounter;
    
    /**
     * Initializes all metric counters and timers
     * 
     * Called after dependency injection to set up metrics.
     * Using lazy initialization pattern to ensure MeterRegistry is available.
     */
    public void initializeMetrics() {
        // Initialize counter for notifications created
        notificationsCreatedCounter = Counter.builder("notifications.created")
                .description("Total number of notifications created")
                .register(meterRegistry);
        
        // Initialize counter for notifications sent successfully
        notificationsSentCounter = Counter.builder("notifications.sent")
                .description("Total number of notifications sent successfully")
                .tag("status", "success")
                .register(meterRegistry);
        
        // Initialize counter for notifications failed
        notificationsFailedCounter = Counter.builder("notifications.failed")
                .description("Total number of notifications that failed")
                .tag("status", "failed")
                .register(meterRegistry);
        
        // Initialize counter for notifications dropped by CEP
        notificationsDroppedCounter = Counter.builder("notifications.dropped")
                .description("Total number of notifications dropped by CEP rules")
                .tag("action", "drop")
                .register(meterRegistry);
        
        // Initialize counter for notifications delayed by CEP
        notificationsDelayedCounter = Counter.builder("notifications.delayed")
                .description("Total number of notifications delayed by CEP rules")
                .tag("action", "delay")
                .register(meterRegistry);
        
        // Initialize counter for Dead Letter Queue
        notificationsDLQCounter = Counter.builder("notifications.dlq")
                .description("Total number of notifications moved to Dead Letter Queue")
                .tag("queue", "dlq")
                .register(meterRegistry);
        
        // Initialize timer for processing duration
        notificationProcessingTimer = Timer.builder("notifications.processing.duration")
                .description("Time taken to process a notification")
                .register(meterRegistry);
        
        // Initialize counter for retry attempts
        retryAttemptsCounter = Counter.builder("notifications.retry")
                .description("Total number of retry attempts")
                .register(meterRegistry);
        
        log.info("Metrics service initialized successfully");
    }
    
    /**
     * Records a notification creation event
     * 
     * @param channel The notification channel (EMAIL, SMS, etc.)
     */
    public void recordNotificationCreated(String channel) {
        // Increment the counter with channel tag for filtering
        Counter.builder("notifications.created")
                .tag("channel", channel)
                .register(meterRegistry)
                .increment();
        
        log.debug("Recorded notification creation metric for channel: {}", channel);
    }
    
    /**
     * Records a successful notification send
     * 
     * @param channel The notification channel
     */
    public void recordNotificationSent(String channel) {
        // Increment success counter with channel tag
        Counter.builder("notifications.sent")
                .tag("channel", channel)
                .tag("status", "success")
                .register(meterRegistry)
                .increment();
        
        log.debug("Recorded notification sent metric for channel: {}", channel);
    }
    
    /**
     * Records a failed notification
     * 
     * @param channel The notification channel
     * @param reason The failure reason
     */
    public void recordNotificationFailed(String channel, String reason) {
        // Increment failure counter with channel and reason tags
        Counter.builder("notifications.failed")
                .tag("channel", channel)
                .tag("status", "failed")
                .tag("reason", reason != null ? reason : "unknown")
                .register(meterRegistry)
                .increment();
        
        log.debug("Recorded notification failed metric for channel: {}, reason: {}", channel, reason);
    }
    
    /**
     * Records a notification dropped by CEP rules
     * 
     * @param ruleId The CEP rule that caused the drop
     */
    public void recordNotificationDropped(String ruleId) {
        // Increment dropped counter with rule ID tag
        Counter.builder("notifications.dropped")
                .tag("rule_id", ruleId)
                .tag("action", "drop")
                .register(meterRegistry)
                .increment();
        
        log.debug("Recorded notification dropped metric for rule: {}", ruleId);
    }
    
    /**
     * Records a notification delayed by CEP rules
     * 
     * @param ruleId The CEP rule that caused the delay
     */
    public void recordNotificationDelayed(String ruleId) {
        // Increment delayed counter with rule ID tag
        Counter.builder("notifications.delayed")
                .tag("rule_id", ruleId)
                .tag("action", "delay")
                .register(meterRegistry)
                .increment();
        
        log.debug("Recorded notification delayed metric for rule: {}", ruleId);
    }
    
    /**
     * Records a notification moved to Dead Letter Queue
     */
    public void recordNotificationDLQ() {
        // Increment DLQ counter
        notificationsDLQCounter.increment();
        
        log.debug("Recorded notification DLQ metric");
    }
    
    /**
     * Records notification processing time
     * 
     * @param durationMs Processing duration in milliseconds
     */
    public void recordProcessingTime(long durationMs) {
        // Record the processing time in the timer
        notificationProcessingTimer.record(durationMs, TimeUnit.MILLISECONDS);
        
        log.debug("Recorded processing time: {} ms", durationMs);
    }
    
    /**
     * Records a retry attempt
     * 
     * @param attemptNumber The retry attempt number (1, 2, 3, etc.)
     */
    public void recordRetryAttempt(int attemptNumber) {
        // Increment retry counter with attempt number tag
        Counter.builder("notifications.retry")
                .tag("attempt", String.valueOf(attemptNumber))
                .register(meterRegistry)
                .increment();
        
        log.debug("Recorded retry attempt metric: attempt {}", attemptNumber);
    }
    
    /**
     * Records CEP rule evaluation time
     * 
     * @param ruleId The CEP rule ID
     * @param durationMs Evaluation duration in milliseconds
     */
    public void recordCEPEvaluationTime(String ruleId, long durationMs) {
        // Record CEP evaluation time with rule ID tag
        Timer.builder("cep.evaluation.duration")
                .tag("rule_id", ruleId)
                .register(meterRegistry)
                .record(durationMs, TimeUnit.MILLISECONDS);
        
        log.debug("Recorded CEP evaluation time for rule {}: {} ms", ruleId, durationMs);
    }
}

