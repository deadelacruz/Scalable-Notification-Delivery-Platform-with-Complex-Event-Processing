package com.notification.platform.application.service;

import com.notification.platform.domain.model.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Dead Letter Queue (DLQ) Service
 * 
 * Purpose: Handles notifications that have failed after all retry attempts.
 * This service provides a mechanism to store unrecoverable failures for
 * manual review, debugging, or alternative processing.
 * 
 * Design Pattern: Separate queue for failed notifications to prevent
 * infinite retry loops and enable manual intervention.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeadLetterQueueService {
    
    // In-memory DLQ: In production, this should be persisted (e.g., database, Redis, or message broker)
    // This allows notifications to survive application restarts
    private final BlockingQueue<Notification> deadLetterQueue = new LinkedBlockingQueue<>();
    
    /**
     * Adds a notification to the Dead Letter Queue
     * 
     * This method is called when a notification has exhausted all retry attempts
     * and cannot be successfully delivered. The notification is moved to DLQ
     * for manual review or alternative processing.
     * 
     * @param notification The notification that has failed after max retries
     */
    public void enqueue(Notification notification) {
        // Log the notification being moved to DLQ for audit purposes
        log.error("Moving notification {} to Dead Letter Queue. Reason: {}", 
                notification.getId(), notification.getFailureReason());
        
        // Add to DLQ - this is a non-blocking operation
        // If queue is full, offer() returns false, but we log it
        boolean added = deadLetterQueue.offer(notification);
        
        if (!added) {
            // In production, this should be persisted to database or external storage
            log.error("Dead Letter Queue is full! Notification {} could not be added. " +
                    "Consider increasing DLQ capacity or persisting to database.", 
                    notification.getId());
        } else {
            log.info("Notification {} successfully added to Dead Letter Queue. " +
                    "Current DLQ size: {}", notification.getId(), deadLetterQueue.size());
        }
    }
    
    /**
     * Retrieves a notification from the Dead Letter Queue
     * 
     * This method blocks until a notification is available.
     * Used by admin tools or manual review processes to process DLQ items.
     * 
     * @return A notification from the DLQ, or null if interrupted
     * @throws InterruptedException if the thread is interrupted while waiting
     */
    public Notification dequeue() throws InterruptedException {
        // Blocking operation: waits until a notification is available
        return deadLetterQueue.take();
    }
    
    /**
     * Gets the current size of the Dead Letter Queue
     * 
     * Useful for monitoring and alerting when DLQ size exceeds thresholds.
     * 
     * @return The number of notifications in the DLQ
     */
    public int size() {
        return deadLetterQueue.size();
    }
    
    /**
     * Checks if the Dead Letter Queue is empty
     * 
     * @return true if DLQ is empty, false otherwise
     */
    public boolean isEmpty() {
        return deadLetterQueue.isEmpty();
    }
    
    /**
     * Removes a specific notification from the Dead Letter Queue
     * 
     * Used when manually reprocessing or removing a notification from DLQ.
     * 
     * @param notification The notification to remove
     * @return true if the notification was removed, false if not found
     */
    public boolean remove(Notification notification) {
        boolean removed = deadLetterQueue.remove(notification);
        if (removed) {
            log.info("Notification {} removed from Dead Letter Queue", notification.getId());
        }
        return removed;
    }
}

