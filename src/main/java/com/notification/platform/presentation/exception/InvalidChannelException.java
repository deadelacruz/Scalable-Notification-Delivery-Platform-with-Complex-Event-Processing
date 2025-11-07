package com.notification.platform.presentation.exception;

import com.notification.platform.domain.model.Channel;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Exception thrown when an invalid channel is provided.
 * 
 * This exception provides a clear error message listing all valid channels
 * to help API consumers understand what values are acceptable.
 */
public class InvalidChannelException extends NotificationPlatformException {
    
    private static final String VALID_CHANNELS = Arrays.stream(Channel.values())
            .map(Channel::name)
            .collect(Collectors.joining(", "));
    
    public InvalidChannelException(String invalidChannel) {
        super(String.format(
            "Invalid channel '%s'. Valid channels are: %s",
            invalidChannel,
            VALID_CHANNELS
        ));
    }
    
    public InvalidChannelException(String invalidChannel, Throwable cause) {
        super(String.format(
            "Invalid channel '%s'. Valid channels are: %s",
            invalidChannel,
            VALID_CHANNELS
        ), cause);
    }
}

