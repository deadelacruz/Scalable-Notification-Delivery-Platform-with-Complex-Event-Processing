package com.notification.platform.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CEPRule {
    private String id;
    private String name;
    private Boolean enabled;
    private RuleType type;
    private String condition;
    private String action;
    private String delayUntil;
    private String description;
    
    public enum RuleType {
        RATE_LIMIT,
        ROUTING,
        DEDUPLICATION,
        ENRICHMENT
    }
}

