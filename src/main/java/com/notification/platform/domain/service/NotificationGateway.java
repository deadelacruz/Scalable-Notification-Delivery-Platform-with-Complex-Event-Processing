package com.notification.platform.domain.service;

import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;

public interface NotificationGateway {
    boolean send(Notification notification);
    boolean supports(Channel channel);
}

