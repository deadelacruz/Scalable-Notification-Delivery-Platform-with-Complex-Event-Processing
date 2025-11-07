package com.notification.platform.application.service;

import com.notification.platform.application.dto.NotificationRequest;
import com.notification.platform.application.dto.NotificationResponse;
import com.notification.platform.application.dto.StatusResponse;
import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;
import com.notification.platform.domain.service.NotificationRepository;
import com.notification.platform.infrastructure.observability.MetricsService;
import com.notification.platform.presentation.exception.InvalidChannelException;
import com.notification.platform.presentation.exception.NotificationNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Notification Service
 * 
 * Purpose: Main service for creating and managing notifications.
 * This is the entry point for the notification creation use case.
 * 
 * Responsibilities:
 * - Create notifications from requests
 * - Persist notifications to database
 * - Enqueue notifications for processing
 * - Retrieve notification status
 * - Record metrics for observability
 * 
 * Design Pattern: Application Service Layer (Use Case Orchestration)
 * 
 * Transaction Management:
 * - Uses @Transactional to ensure atomicity of create operations
 * - Ensures notification is saved before enqueueing
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
    
    // Repository for persistence operations
    private final NotificationRepository repository;
    
    // Queue service for asynchronous processing
    private final NotificationQueueService queueService;
    
    // Metrics service for observability
    private final MetricsService metricsService;
    
    /**
     * Creates a new notification and pushes it into the asynchronous pipeline.
     *
     * Detailed execution steps and how each layer collaborates:
     * <ol>
     *     <li>Interpret the external {@link NotificationRequest} and normalize the channel value into the
     *     domain {@link Channel} enumeration, providing a defensive guard against malformed payloads.</li>
     *     <li>Build a new {@link Notification} aggregate using the factory method, pre-populating lifecycle
     *     metadata such as identifiers, timestamps, and initial status (QUEUED).</li>
     *     <li>Persist the aggregate via {@link NotificationRepository#save} so CEP rule lookups and status
     *     polling can immediately see the record—even if downstream queueing or processing later fails.</li>
     *     <li>Offer the persisted entity to the in-memory queue through {@link NotificationQueueService#enqueue}.
     *     The queue decouples API latency from throughput and allows worker threads to process events in parallel.</li>
     *     <li>Record metrics through {@link MetricsService} to feed Prometheus, providing observability into
     *     publication volume broken down by channel.</li>
     *     <li>Return a {@link NotificationResponse} snapshot to the caller, conveying the database-generated
     *     identifiers and initial status for subsequent tracking.</li>
     * </ol>
     *
     * @param request The notification creation request
     * @return NotificationResponse with created notification details
     */
    @Transactional
    public NotificationResponse createNotification(NotificationRequest request) {
        log.info("Creating notification for user: {}, channel: {}", 
                request.getUserId(), request.getChannel());
        
        // Convert channel string to Channel enum
        // @ValidChannel annotation should catch invalid channels at DTO validation level,
        // but we add a try-catch here as a safety net in case validation is bypassed
        Channel channel;
        try {
            channel = Channel.valueOf(request.getChannel().toUpperCase().trim());
        } catch (IllegalArgumentException e) {
            throw new InvalidChannelException(request.getChannel(), e);
        }
        
        // Create notification domain object using factory method
        // Factory method ensures proper initialization (ID, timestamps, status)
        Notification notification = Notification.create(
                request.getUserId(),
                request.getCountry(),
                channel,
                request.getMessage(),
                request.getScheduleAt()
        );
        
        // Persist notification to database
        // This ensures notification is saved even if enqueue fails
        Notification saved = repository.save(notification);
        
        // Enqueue notification for asynchronous processing
        // Returns false if queue is full (should be handled in production)
        boolean enqueued = queueService.enqueue(saved);
        
        if (!enqueued) {
            // Queue is full - log warning
            // In production, consider: circuit breaker, rate limiting, or scaling
            log.warn("Notification {} created but could not be enqueued. " +
                    "Queue may be full.", saved.getId());
        }
        
        // Record metric for notification creation
        metricsService.recordNotificationCreated(channel.name());
        
        // Map domain model to response DTO
        return mapToResponse(saved);
    }
    
    /**
     * Retrieves the latest persisted status for the supplied notification identifier.
     *
     * The repository interaction returns the same domain object that is continually mutated by the
     * background worker pipeline (CEP decisions, retries, final outcomes). By mapping it to a
     * {@link StatusResponse} we supply clients with a read-only view containing retry counters and
     * failure descriptions.
     *
     * @param id The notification UUID
     * @return StatusResponse with current notification status
     * @throws NotificationNotFoundException if notification not found
     */
    public StatusResponse getStatus(UUID id) {
        log.debug("Getting status for notification: {}", id);
        
        // Find notification by ID
        // Returns Optional to handle not found case
        return repository.findById(id)
                .map(this::mapToStatusResponse)
                .orElseThrow(() -> new NotificationNotFoundException(id));
    }
    
    /**
     * Maps Notification domain model to NotificationResponse DTO
     * 
     * Purpose: Separates domain model from API contract
     * 
     * @param notification The domain model
     * @return NotificationResponse DTO
     */
    private NotificationResponse mapToResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .userId(notification.getUserId())
                .country(notification.getCountry())
                .channel(notification.getChannel().name())
                .message(notification.getMessage())
                .scheduleAt(notification.getScheduleAt())
                .status(notification.getStatus().name())
                .createdAt(notification.getCreatedAt())
                .retryCount(notification.getRetryCount())
                .failureReason(notification.getFailureReason())
                .build();
    }
    
    /**
     * Maps Notification domain model to StatusResponse DTO
     * 
     * Purpose: Provides minimal status information for status queries
     * 
     * @param notification The domain model
     * @return StatusResponse DTO
     */
    private StatusResponse mapToStatusResponse(Notification notification) {
        return StatusResponse.builder()
                .id(notification.getId())
                .status(notification.getStatus().name())
                .updatedAt(notification.getUpdatedAt())
                .retryCount(notification.getRetryCount())
                .failureReason(notification.getFailureReason())
                .build();
    }
}

