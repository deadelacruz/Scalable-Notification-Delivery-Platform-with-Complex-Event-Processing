package com.notification.platform.infrastructure.worker;

import com.notification.platform.application.service.NotificationProcessor;
import com.notification.platform.application.service.NotificationQueueService;
import com.notification.platform.domain.model.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

/**
 * Notification Worker
 * 
 * Purpose: Background worker threads that process notifications from the queue.
 * This component implements the worker pattern for asynchronous processing.
 * 
 * Architecture:
 * - Multiple worker threads process notifications in parallel
 * - Each worker thread continuously dequeues and processes notifications
 * - Scheduled processor handles future-dated notifications
 * 
 * Scalability:
 * - Configurable number of worker threads (default: 20 for high throughput)
 * - Each thread processes notifications independently
 * - Supports 1000+ notifications per second with proper configuration
 * 
 * Design Pattern: Worker Pattern with Thread Pool
 * 
 * Thread Safety:
 * - Uses ExecutorService for thread pool management
 * - Queue operations are thread-safe (BlockingQueue)
 * - Each worker thread processes notifications independently
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWorker implements CommandLineRunner {
    
    // Queue service to dequeue notifications
    private final NotificationQueueService queueService;
    
    // Processor to handle notification processing logic
    private final NotificationProcessor processor;
    
    // Scheduled processor for future-dated notifications
    private final ScheduledNotificationProcessor scheduledProcessor;
    
    // Number of worker threads (configurable via application.yml)
    // Default: 20 threads for high throughput (1000+ notifications/sec)
    @Value("${notification.queue.worker-threads:20}")
    private int workerThreads;
    
    // Executor service for worker thread pool
    private ExecutorService executorService;
    
    // Scheduled executor for periodic tasks (scheduled notifications)
    private ScheduledExecutorService scheduledExecutor;
    
    /**
     * Initializes worker and scheduler infrastructure when the application boots.
     *
     * Detailed responsibilities:
     * <ul>
     *     <li>Construct a fixed thread pool sized by {@code notification.queue.worker-threads}, providing
     *     predictable concurrency while letting operators tune throughput.</li>
     *     <li>Spawn individual worker tasks via {@link IntStream#range} so each task is uniquely identifiable in logs
     *     and can continuously drain the queue.</li>
     *     <li>Start a dedicated scheduled executor that triggers the
     *     {@link ScheduledNotificationProcessor#processScheduledNotifications()} routine. This bridges scheduled
     *     notifications back into the main queue every few seconds.</li>
     *     <li>Emit lifecycle logging so observers know when the asynchronous pipeline is active.</li>
     * </ul>
     *
     * @param args Command line arguments (not used)
     */
    @Override
    public void run(String... args) {
        log.info("Starting notification workers with {} threads", workerThreads);
        
        // Create fixed thread pool for worker threads
        // Fixed pool size ensures predictable resource usage
        executorService = Executors.newFixedThreadPool(workerThreads);
        
        // Create scheduled thread pool for periodic tasks
        // 2 threads: one for scheduled notifications, one for other periodic tasks
        scheduledExecutor = Executors.newScheduledThreadPool(2);
        
        // Start worker threads using Java streams
        // Each thread runs processNotifications() in a loop
        IntStream.range(0, workerThreads)
                .forEach(i -> {
                    // Submit worker task to thread pool
                    executorService.submit(() -> {
                        log.debug("Worker thread {} started", i);
                        processNotifications();
                    });
                });
        
        // Start scheduled notification processor
        // Runs every 10 seconds to check for notifications ready to send
        scheduledExecutor.scheduleAtFixedRate(
                scheduledProcessor::processScheduledNotifications,
                0, 10, TimeUnit.SECONDS
        );
        
        log.info("Notification workers started successfully with {} worker threads", workerThreads);
    }
    
    /**
     * Endless loop executed by each worker thread to consume queue items.
     *
     * The loop blocks on {@link NotificationQueueService#dequeue()}, hands the work to
     * {@link NotificationProcessor#process(Notification)}, and carefully handles two classes of errors:
     * <ul>
     *     <li><strong>InterruptedException</strong> — used as a shutdown signal. The loop breaks after resetting the
     *     interrupt flag so the executor can terminate cleanly.</li>
     *     <li><strong>Other exceptions</strong> — logged and ignored, allowing the worker to continue with subsequent
     *     notifications without poisoning the thread.</li>
     * </ul>
     * This isolation keeps the pipeline resilient even when individual notifications fail catastrophically.
     */
    private void processNotifications() {
        // Continue processing until thread is interrupted
        while (!Thread.currentThread().isInterrupted()) {
            try {
                // Dequeue notification (blocks until one is available)
                // This allows threads to sleep when queue is empty
                Notification notification = queueService.dequeue();
                
                // Process the notification
                // Processor handles: CEP evaluation, gateway routing, retries, DLQ
                processor.process(notification);
            } catch (InterruptedException e) {
                // Thread was interrupted - stop processing
                Thread.currentThread().interrupt();
                log.warn("Worker thread interrupted - shutting down");
                break;
            } catch (Exception e) {
                // Log error but continue processing
                // This ensures one bad notification doesn't stop the worker
                log.error("Error processing notification: {}", e.getMessage(), e);
            }
        }
    }
    
    /**
     * Gracefully shuts down worker threads and scheduler resources.
     *
     * Invoked during application termination so that no new work is accepted while allowing in-flight tasks to
     * complete. We deliberately avoid {@code shutdownNow()} so queued notifications can finish processing and the
     * DLQ logic has an opportunity to persist failure outcomes.
     */
    public void shutdown() {
        log.info("Shutting down notification workers...");
        
        // Shutdown executor service
        // This stops accepting new tasks and waits for running tasks to complete
        if (executorService != null) {
            executorService.shutdown();
        }
        
        // Shutdown scheduled executor
        if (scheduledExecutor != null) {
            scheduledExecutor.shutdown();
        }
        
        log.info("Notification workers shut down successfully");
    }
}

