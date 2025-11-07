package com.notification.platform.application.service;

import com.notification.platform.domain.model.CEPResult;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;
import com.notification.platform.domain.service.CEPEngine;
import com.notification.platform.application.service.CEPRuleService;
import com.notification.platform.domain.service.NotificationGateway;
import com.notification.platform.domain.service.NotificationRepository;
import com.notification.platform.infrastructure.observability.MetricsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Notification Processor Service
 * 
 * Purpose: Orchestrates the processing of notifications through the complete lifecycle:
 * 1. CEP rule evaluation
 * 2. Gateway selection and delivery
 * 3. Retry handling
 * 4. Dead Letter Queue management
 * 5. Metrics collection
 * 
 * Design Pattern: Service Layer pattern with Transactional boundaries
 * 
 * Responsibilities:
 * - Process queued notifications
 * - Evaluate CEP rules
 * - Route to appropriate gateway
 * - Handle failures and retries
 * - Move to DLQ after max retries
 * - Record metrics for observability
 * 
 * Fault Tolerance:
 * - Handles transient gateway failures with retries
 * - Moves unrecoverable failures to DLQ
 * - Records metrics for monitoring
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationProcessor {
    
    // Repository for persistence operations
    private final NotificationRepository repository;
    
    // CEP Engine for rule evaluation
    private final CEPEngine cepEngine;
    
    // Service to load CEP rules
    private final CEPRuleService ruleService;
    
    // Resolver to find appropriate gateway for channel
    private final NotificationGatewayResolver gatewayResolver;
    
    // Service to handle retry logic with exponential backoff
    private final RetryService retryService;
    
    // Dead Letter Queue service for unrecoverable failures
    private final DeadLetterQueueService deadLetterQueueService;
    
    // Metrics service for observability
    private final MetricsService metricsService;
    
    // Maximum number of retry attempts before moving to DLQ
    @Value("${notification.retry.max-attempts:3}")
    private int maxRetryAttempts;
    
    /**
     * Central orchestrator for the notification lifecycle once a worker dequeues an item.
     *
     * Expanded walkthrough of the collaborative flow:
     * <ol>
     *     <li><strong>Scheduling guard:</strong> Workers may pick up scheduled items early. We therefore
     *     skip processing if {@link Notification#getScheduleAt()} is in the future, allowing the
     *     {@link com.notification.platform.infrastructure.worker.ScheduledNotificationProcessor} to re-enqueue
     *     it when time arrives.</li>
     *     <li><strong>Status transition:</strong> Persist the status change to PROCESSING so pollers immediately
     *     observe that work has started, then flush to the repository to maintain an authoritative record.</li>
     *     <li><strong>CEP evaluation:</strong> Fetch enabled rules from {@link CEPRuleService}, feed them with the
     *     notification through {@link CEPEngine}, and handle DROP/DELAY outcomes early, updating persistence and
     *     emitting metrics to indicate CEP-driven decisions.</li>
     *     <li><strong>Delivery attempt:</strong> Resolve the proper {@link NotificationGateway} implementation
     *     based on channel (email, SMS, etc.), invoke the transport, and branch on success/failure.</li>
     *     <li><strong>Failure handling:</strong> On gateway errors or exceptions, delegate to
     *     {@link #handleFailure(Notification, String)} which encapsulates retry bookkeeping and DLQ logic.</li>
     *     <li><strong>Metrics:</strong> Regardless of outcome, record execution duration for Prometheus so operators
     *     can monitor latency and backlog trends.</li>
     * </ol>
     *
     * @param notification The notification to process
     */
    @Transactional
    public void process(Notification notification) {
        // Record start time for processing duration metric
        long startTime = System.currentTimeMillis();
        
        log.info("Processing notification: {}", notification.getId());
        
        // Check if notification is scheduled for future delivery
        // If scheduleAt is in the future, skip processing (will be picked up by scheduled processor)
        if (notification.getScheduleAt().isAfter(Instant.now())) {
            log.debug("Notification {} is scheduled for future, skipping", notification.getId());
            return;
        }
        
        // Mark notification as being processed
        // This status indicates the notification is actively being handled
        notification.markAsProcessing();
        repository.save(notification);
        
        // Step 1: Evaluate CEP (Complex Event Processing) rules
        // CEP rules can drop, delay, or allow the notification to proceed
        List<com.notification.platform.domain.model.CEPRule> rules = ruleService.getEnabledRules();
        CEPResult cepResult = cepEngine.evaluate(notification, rules);
        
        // If CEP rules indicate the notification should not be processed
        // (e.g., rate limit exceeded, duplicate detected, quiet hours)
        if (!cepResult.isShouldProcess()) {
            // Handle the CEP result (DROP or DELAY action)
            handleCEPResult(notification, cepResult);
            
            // Record processing time even for dropped/delayed notifications
            long duration = System.currentTimeMillis() - startTime;
            metricsService.recordProcessingTime(duration);
            return;
        }
        
        // Step 2: Send notification via appropriate gateway
        // Resolve the gateway based on channel (EMAIL, SMS, etc.)
        try {
            NotificationGateway gateway = gatewayResolver.resolve(notification.getChannel());
            
            // Attempt to send the notification
            // Gateway returns true on success, false on failure
            boolean success = gateway.send(notification);
            
            if (success) {
                // Notification sent successfully
                notification.markAsSent();
                log.info("Notification {} sent successfully via {}", 
                        notification.getId(), notification.getChannel());
                
                // Record success metric
                metricsService.recordNotificationSent(notification.getChannel().name());
            } else {
                // Gateway returned failure (non-exception failure)
                handleFailure(notification, "Gateway returned failure");
            }
        } catch (Exception e) {
            // Exception occurred during sending (network error, timeout, etc.)
            log.error("Error sending notification {}: {}", notification.getId(), e.getMessage(), e);
            handleFailure(notification, e.getMessage());
        }
        
        // Save final state of notification
        repository.save(notification);
        
        // Record processing duration metric
        long duration = System.currentTimeMillis() - startTime;
        metricsService.recordProcessingTime(duration);
    }
    
    /**
     * Applies the outcome returned by the CEP engine.
     *
     * When the engine signals DROP we snapshot the reason, update persistence, and emit metrics so the
     * wider system observes demand shedding caused by business rules. When DELAY is requested we transition
     * the status, update the next schedule, and allow the scheduler to resurface the notification later.
     *
     * @param notification The notification being processed
     * @param result The CEP evaluation result
     */
    private void handleCEPResult(Notification notification, CEPResult result) {
        if ("DROP".equals(result.getAction())) {
            // Notification should be dropped (e.g., rate limit, duplicate)
            notification.markAsDropped(result.getReason());
            log.info("Notification {} dropped by CEP rule: {}", 
                    notification.getId(), result.getReason());
            
            // Record dropped metric
            metricsService.recordNotificationDropped("cep-rule");
        } else if ("DELAY".equals(result.getAction())) {
            // Notification should be delayed (e.g., quiet hours)
            notification.markAsDelayed();
            if (result.getDelayUntil() != null) {
                // Update schedule to the delay time
                notification.setScheduleAt(result.getDelayUntil());
            }
            log.info("Notification {} delayed until: {}", 
                    notification.getId(), result.getDelayUntil());
            
            // Record delayed metric
            metricsService.recordNotificationDelayed("cep-rule");
        }
        
        // Persist the updated notification state
        repository.save(notification);
    }
    
    /**
     * Consolidates retry bookkeeping and DLQ escalation when delivery fails.
     *
     * Behaviour summary:
     * <ul>
     *     <li>If the attempt count has not exceeded {@code maxRetryAttempts}, mark the notification as RETRYING,
     *     increment the counter, and hand the object to {@link RetryService} which schedules an exponential
     *     backoff requeue.</li>
     *     <li>Once the retry budget is exhausted we finalize the record as FAILED, capture the reason, and
     *     forward to {@link DeadLetterQueueService} for manual or alternative processing.</li>
     *     <li>In both paths we emit targeted metrics so operators can inspect retry pressure, failures per channel,
     *     and DLQ inflow.</li>
     * </ul>
     *
     * @param notification The failed notification
     * @param reason The failure reason
     */
    private void handleFailure(Notification notification, String reason) {
        // Get current retry count (null-safe)
        int currentRetryCount = notification.getRetryCount() != null ? 
                notification.getRetryCount() : 0;
        
        // Check if we have retry attempts remaining
        if (currentRetryCount < maxRetryAttempts) {
            // Mark as retrying and increment retry count
            notification.markAsRetrying();
            
            // Schedule retry with exponential backoff
            retryService.scheduleRetry(notification);
            
            log.info("Notification {} will be retried (attempt {}/{})", 
                    notification.getId(), currentRetryCount + 1, maxRetryAttempts);
            
            // Record retry metric
            metricsService.recordRetryAttempt(currentRetryCount + 1);
        } else {
            // All retry attempts exhausted - move to Dead Letter Queue
            notification.markAsFailed(reason);
            
            // Move to DLQ for manual review or alternative processing
            deadLetterQueueService.enqueue(notification);
            
            log.error("Notification {} failed after {} attempts: {}. Moved to DLQ.", 
                    notification.getId(), currentRetryCount, reason);
            
            // Record failure and DLQ metrics
            metricsService.recordNotificationFailed(
                    notification.getChannel().name(), reason);
            metricsService.recordNotificationDLQ();
        }
    }
}

