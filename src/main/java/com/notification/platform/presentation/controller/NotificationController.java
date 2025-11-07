package com.notification.platform.presentation.controller;

import com.notification.platform.application.dto.NotificationRequest;
import com.notification.platform.application.dto.NotificationResponse;
import com.notification.platform.application.dto.StatusResponse;
import com.notification.platform.application.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Notification Controller
 * 
 * Purpose: REST API endpoints for notification management.
 * This is the presentation layer that handles HTTP requests and responses.
 * 
 * Responsibilities:
 * - Accept notification creation requests
 * - Return notification status queries
 * - Validate request DTOs
 * - Map HTTP responses
 * 
 * API Documentation:
 * - Swagger/OpenAPI documentation available at /swagger-ui.html
 * - OpenAPI spec available at /v3/api-docs
 * 
 * Design Pattern: REST Controller with DTO mapping
 */
@Slf4j
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
@Tag(name = "Notifications", description = "Notification management API endpoints")
public class NotificationController {
    
    // Service layer for business logic
    private final NotificationService notificationService;
    
    /**
     * Creates a new notification
     *
     * Endpoint: POST /api/notifications
     *
     * Extended flow description so readers can understand how the request
     * propagates across the platform:
     * <ol>
     *     <li>Validate the incoming JSON payload and convert it into a {@link NotificationRequest}.</li>
     *     <li>Delegate to {@link NotificationService#createNotification} which orchestrates domain creation,
     *     persistence, queueing, metrics emission, and returns a {@link NotificationResponse}.</li>
     *     <li>The service persists the new notification through the domain repository, immediately making it
     *     available for status polling and CEP lookups.</li>
     *     <li>After persistence the service pushes the notification onto the in-memory queue. Worker threads
     *     will eventually pick it up, evaluate CEP rules, and route it to the proper gateway.</li>
     *     <li>This controller responds with HTTP 201 (Created) containing the queued notification descriptor
     *     so clients can track the object through {@code GET /api/notifications/{id}/status}.</li>
     * </ol>
     *
     * @param request The notification creation request (validated)
     * @return NotificationResponse with created notification details
     */
    @PostMapping
    @Operation(
            summary = "Create a new notification",
            description = "Creates a notification and enqueues it for asynchronous processing. " +
                    "The notification will be processed by worker threads and sent via the specified channel."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Notification created successfully",
                    content = @Content(schema = @Schema(implementation = NotificationResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request data"
            )
    })
    public ResponseEntity<NotificationResponse> createNotification(
            @Parameter(description = "Notification creation request", required = true)
            @Valid @RequestBody NotificationRequest request) {
        // Log the incoming request for debugging
        log.info("Received notification request for user: {}, channel: {}", 
                request.getUserId(), request.getChannel());
        
        // Delegate to service layer for business logic
        // Service handles: validation, persistence, enqueueing, metrics
        NotificationResponse response = notificationService.createNotification(request);
        
        // Return 201 CREATED status with response body
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    /**
     * Retrieves the latest status of a specific notification
     *
     * Endpoint: GET /api/notifications/{id}/status
     *
     * Flow overview:
     * <ol>
     *     <li>Look up the immutable notification record via {@link NotificationService#getStatus}.</li>
     *     <li>The service queries the domain repository which reflects updates from the worker pipeline
     *     (status transitions, retry counters, CEP actions).</li>
     *     <li>If the notification is missing, the service raises {@link com.notification.platform.presentation.exception.NotificationNotFoundException}
     *     which the global exception handler converts into a 404 response.</li>
     *     <li>Otherwise we return the {@link StatusResponse}, enabling clients to react to state changes
     *     such as SENT, FAILED, DROPPED, RETRYING, or DELAYED.</li>
     * </ol>
     *
     * @param id The notification UUID
     * @return StatusResponse with current notification status
     */
    @GetMapping("/{id}/status")
    @Operation(
            summary = "Get notification status",
            description = "Retrieves the current status of a notification by its ID. " +
                    "Status can be: QUEUED, PROCESSING, SENT, FAILED, RETRYING, DROPPED, DELAYED"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Notification status retrieved successfully",
                    content = @Content(schema = @Schema(implementation = StatusResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Notification not found"
            )
    })
    public ResponseEntity<StatusResponse> getStatus(
            @Parameter(description = "Notification UUID", required = true)
            @PathVariable UUID id) {
        // Log the status query for debugging
        log.debug("Getting status for notification: {}", id);
        
        // Delegate to service layer
        // Service handles: database lookup, DTO mapping
        StatusResponse response = notificationService.getStatus(id);
        
        // Return 200 OK with status response
        return ResponseEntity.ok(response);
    }
}

