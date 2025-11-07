package com.notification.platform.application.service;

import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.service.NotificationGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class NotificationGatewayResolver {
    
    private final List<NotificationGateway> gateways;
    
    /**
     * Selects the concrete {@link NotificationGateway} responsible for the given channel. The list of gateways is
     * injected by Spring, so adding a new implementation automatically participates in resolution without touching
     * calling code. Throwing an exception keeps failures explicit if configuration is missing.
     */
    public NotificationGateway resolve(Channel channel) {
        return gateways.stream()
                .filter(gateway -> gateway.supports(channel))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No gateway found for channel: " + channel));
    }
}

