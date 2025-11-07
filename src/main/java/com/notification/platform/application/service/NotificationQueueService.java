package com.notification.platform.application.service;

import com.notification.platform.domain.model.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Notification Queue Service
 * 
 * Purpose: Manages the in-memory queue for asynchronous notification processing.
 * This service provides a thread-safe queue that decouples notification creation
 * from processing, enabling high throughput (1000+ notifications/second).
 * 
 * Architecture:
 * - Uses LinkedBlockingQueue for thread-safe operations
 * - Configurable capacity to handle traffic bursts
 * - Non-blocking enqueue (offer) to prevent API blocking
 * - Blocking dequeue (take) for worker threads
 * 
 * Scalability:
 * - Supports 1000+ notifications per second
 * - Configurable queue capacity (default: 10000)
 * - Multiple worker threads process in parallel
 * 
 * Future Enhancement:
 * - Replace with distributed queue (RabbitMQ, Kafka) for production
 * - Add persistence for queue durability
 * - Implement priority queues for urgent notifications
 */
@Slf4j
@Service
public class NotificationQueueService {
    
    // Thread-safe blocking queue for notifications
    // LinkedBlockingQueue provides FIFO ordering and thread safety
    // Capacity is configurable via application.yml for scalability
    private final BlockingQueue<Notification> queue;
    
    /**
     * Constructor that initializes queue with configurable capacity
     * 
     * @param capacity Maximum number of notifications the queue can hold
     *                 Default: 10000 to handle high throughput
     */
    public NotificationQueueService(@Value("${notification.queue.capacity:10000}") int capacity) {
        // Initialize queue with specified capacity
        // Bounded queue prevents memory issues during traffic spikes
        this.queue = new LinkedBlockingQueue<>(capacity);
        log.info("Notification queue initialized with capacity: {}", capacity);
    }
    
    /**
     * Attempts to enqueue a notification for downstream worker processing.
     *
     * Design considerations explained:
     * <ul>
     *     <li>We intentionally use {@link java.util.concurrent.BlockingQueue#offer(Object)} to avoid blocking
     *     the HTTP request thread; even under load the API responds quickly and can surface queue saturation.</li>
     *     <li>Because the queue is bounded, a {@code false} return value signals back-pressure. Callers can respond by
     *     logging, emitting metrics, or in the future implementing admission control.</li>
     *     <li>Each successful enqueue is accompanied by debug logging to aid in tracking queue depth as part of
     *     operational observability.</li>
     * </ul>
     *
     * @param notification The notification to enqueue
     * @return true if notification was added, false if queue is full
     */
    public boolean enqueue(Notification notification) {
        // Log the enqueue operation for debugging
        log.debug("Enqueuing notification: {}", notification.getId());
        
        // Non-blocking offer: returns immediately
        // Returns true if added, false if queue is full
        boolean added = queue.offer(notification);
        
        if (!added) {
            // Queue is full - this indicates system is under heavy load
            // In production, consider: circuit breaker, rate limiting, or scaling workers
            log.warn("Queue is full! Notification {} could not be enqueued. " +
                    "Consider increasing queue capacity or worker threads.", 
                    notification.getId());
        } else {
            // Successfully enqueued
            log.debug("Notification {} enqueued successfully. Queue size: {}", 
                    notification.getId(), queue.size());
        }
        
        return added;
    }
    
    /**
     * Dequeues the next available notification, blocking until work arrives.
     *
     * Worker threads call this continuously; the {@link java.util.concurrent.BlockingQueue#take()} semantics allow
     * them to sleep instead of spin when the system is idle, reducing CPU usage while still reacting quickly
     * to new load. Interruption is propagated upward so the worker can shut down gracefully during application
     * termination.
     *
     * @return The next notification from the queue
     * @throws InterruptedException if the thread is interrupted while waiting
     */
    public Notification dequeue() throws InterruptedException {
        // Blocking take: waits until a notification is available
        // This allows worker threads to sleep when queue is empty
        return queue.take();
    }
    
    /**
     * Gets the current size of the queue
     * 
     * Useful for monitoring queue depth and detecting backpressure.
     * 
     * @return The number of notifications currently in the queue
     */
    public int size() {
        return queue.size();
    }
    
    /**
     * Checks if the queue is empty
     * 
     * @return true if queue is empty, false otherwise
     */
    public boolean isEmpty() {
        return queue.isEmpty();
    }
    
    /**
     * Gets the remaining capacity of the queue
     * 
     * @return The number of additional notifications the queue can hold
     */
    public int remainingCapacity() {
        return queue.remainingCapacity();
    }
}

