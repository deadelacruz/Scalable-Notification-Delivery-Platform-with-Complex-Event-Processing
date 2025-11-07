package com.notification.platform.application.service;

import com.notification.platform.domain.model.CEPRule;
import com.notification.platform.domain.service.CEPRuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CEPRuleService {
    
    private final CEPRuleRepository ruleRepository;
    
    /**
     * Returns the currently enabled CEP rules. This service acts as a thin abstraction over the repository so the
     * application layer can remain agnostic about storage (JSON, database, remote service). The filtering step keeps
     * rule toggling declarative in configuration.
     */
    public List<CEPRule> getEnabledRules() {
        return ruleRepository.findAll().stream()
                .filter(rule -> Boolean.TRUE.equals(rule.getEnabled()))
                .collect(Collectors.toList());
    }
}

