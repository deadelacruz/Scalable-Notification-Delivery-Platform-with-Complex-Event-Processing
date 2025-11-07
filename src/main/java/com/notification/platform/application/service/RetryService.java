package com.notification.platform.application.service;

import com.notification.platform.domain.model.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Retry Service
 * 
 * Purpose: Handles retry logic with exponential backoff for failed notifications.
 * This service schedules retries with increasing delays to handle transient failures.
 * 
 * Retry Strategy:
 * - Exponential backoff: delay = initialDelay * (multiplier ^ retryCount)
 * - Example: 1s, 2s, 4s, 8s for retries 1, 2, 3, 4
 * - Prevents overwhelming external services during outages
 * - Gives time for transient issues to resolve
 * 
 * Configuration:
 * - initial-delay-ms: Base delay in milliseconds (default: 1000ms)
 * - multiplier: Exponential multiplier (default: 2.0)
 * - max-attempts: Maximum retries before DLQ (configured in NotificationProcessor)
 * 
 * Design Pattern: Strategy Pattern for retry logic
 * 
 * Thread Safety:
 * - Uses ScheduledExecutorService for thread-safe scheduling
 * - Each retry is scheduled independently
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetryService {
    
    // Queue service to re-enqueue notifications after delay
    private final NotificationQueueService queueService;
    
    // Scheduled executor for delayed retry execution
    // Thread pool size: 5 (configurable based on retry volume)
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(5);
    
    // Initial delay before first retry (in milliseconds)
    // Default: 1000ms (1 second)
    @Value("${notification.retry.initial-delay-ms:1000}")
    private long initialDelayMs;
    
    // Exponential backoff multiplier
    // Each retry delay = initialDelay * (multiplier ^ retryCount)
    // Default: 2.0 (doubles delay each retry)
    @Value("${notification.retry.multiplier:2.0}")
    private double multiplier;
    
    /**
     * Schedules a retry for a failed notification with exponential backoff.
     *
     * How it plugs into the larger system:
     * <ul>
     *     <li>Called exclusively from {@link NotificationProcessor#handleFailure(Notification, String)} once the
     *     processor decides the failure is transient and within the retry budget.</li>
     *     <li>Calculates the delay using {@code initialDelayMs * multiplier^retryCount}, ensuring progressive spacing
     *     to protect external gateways.</li>
     *     <li>After the delay elapses, the scheduler simply re-enqueues the same domain object, allowing the normal
     *     worker + CEP pipeline to re-run without special-case logic.</li>
     * </ul>
     *
     * @param notification The notification to retry
     */
    public void scheduleRetry(Notification notification) {
        // Get current retry count (null-safe)
        // Retry count is incremented in NotificationProcessor before calling this
        int retryCount = notification.getRetryCount() != null ? notification.getRetryCount() : 0;
        
        // Calculate exponential backoff delay
        // Formula: delay = initialDelay * (multiplier ^ retryCount)
        long delay = (long) (initialDelayMs * Math.pow(multiplier, retryCount));
        
        log.info("Scheduling retry for notification {} in {} ms (attempt {})", 
                notification.getId(), delay, retryCount);
        
        // Schedule the retry task
        // The task will execute after the calculated delay
        scheduler.schedule(() -> {
            try {
                // Re-enqueue the notification for processing
                // This puts it back in the queue for worker threads to pick up
                boolean enqueued = queueService.enqueue(notification);
                
                if (enqueued) {
                    log.info("Notification {} re-enqueued for retry attempt {}", 
                            notification.getId(), retryCount);
                } else {
                    log.warn("Notification {} could not be re-enqueued. Queue may be full.", 
                            notification.getId());
                }
            } catch (Exception e) {
                // Log error but don't throw - retry scheduling should be resilient
                log.error("Error scheduling retry for notification {}: {}", 
                        notification.getId(), e.getMessage(), e);
            }
        }, delay, TimeUnit.MILLISECONDS);
    }
}

