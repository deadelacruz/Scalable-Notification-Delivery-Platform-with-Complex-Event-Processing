package com.notification.platform.application.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.notification.platform.application.dto.validation.ValidChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {
    @NotBlank(message = "user_id is required")
    private String userId;
    
    @NotBlank(message = "country is required")
    private String country;
    
    @NotNull(message = "channel is required")
    @ValidChannel(message = "Invalid channel. Valid channels are: EMAIL, SMS, PUSH, SLACK")
    private String channel;
    
    @NotBlank(message = "message is required")
    private String message;
    
    // Jackson's JSR310 module automatically handles ISO-8601 format (e.g., "2025-11-07T05:45:00.000Z")
    private Instant scheduleAt;
}

