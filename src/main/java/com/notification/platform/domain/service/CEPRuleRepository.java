package com.notification.platform.domain.service;

import com.notification.platform.domain.model.CEPRule;

import java.util.List;

public interface CEPRuleRepository {
    List<CEPRule> findAll();
    void reload();
}

