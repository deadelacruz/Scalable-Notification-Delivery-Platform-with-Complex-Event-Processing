package com.notification.platform.domain.service;

import com.notification.platform.domain.model.CEPResult;
import com.notification.platform.domain.model.Notification;

import java.util.List;

public interface CEPEngine {
    CEPResult evaluate(Notification notification, List<com.notification.platform.domain.model.CEPRule> rules);
}

