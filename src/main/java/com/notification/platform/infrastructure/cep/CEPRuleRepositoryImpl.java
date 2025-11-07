package com.notification.platform.infrastructure.cep;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.platform.domain.model.CEPRule;
import com.notification.platform.domain.service.CEPRuleRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Repository
public class CEPRuleRepositoryImpl implements CEPRuleRepository {
    
    private final Resource rulesConfig;
    private final ObjectMapper objectMapper;
    private List<CEPRule> cachedRules;
    
    public CEPRuleRepositoryImpl(@Value("${notification.cep.rules-config:classpath:rules-config.json}") 
                                 Resource rulesConfig,
                                 ObjectMapper objectMapper) {
        this.rulesConfig = rulesConfig;
        this.objectMapper = objectMapper;
        loadRules();
    }
    
    @Override
    public List<CEPRule> findAll() {
        return cachedRules;
    }
    
    @Override
    public void reload() {
        loadRules();
    }
    
    private void loadRules() {
        try {
            RulesConfig config = objectMapper.readValue(rulesConfig.getInputStream(), RulesConfig.class);
            cachedRules = Arrays.stream(config.getRules())
                    .map(this::mapToCEPRule)
                    .collect(Collectors.toList());
            log.info("Loaded {} CEP rules", cachedRules.size());
        } catch (IOException e) {
            log.error("Error loading CEP rules: {}", e.getMessage(), e);
            cachedRules = List.of();
        }
    }
    
    private CEPRule mapToCEPRule(RuleConfig ruleConfig) {
        return CEPRule.builder()
                .id(ruleConfig.getId())
                .name(ruleConfig.getName())
                .enabled(ruleConfig.getEnabled())
                .type(CEPRule.RuleType.valueOf(ruleConfig.getType()))
                .condition(ruleConfig.getCondition())
                .action(ruleConfig.getAction())
                .delayUntil(ruleConfig.getDelayUntil())
                .description(ruleConfig.getDescription())
                .build();
    }
    
    // Inner classes for JSON deserialization
    private static class RulesConfig {
        private RuleConfig[] rules;
        
        public RuleConfig[] getRules() {
            return rules;
        }
        
        public void setRules(RuleConfig[] rules) {
            this.rules = rules;
        }
    }
    
    private static class RuleConfig {
        private String id;
        private String name;
        private Boolean enabled;
        private String type;
        private String condition;
        private String action;
        private String delayUntil;
        private String description;
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Boolean getEnabled() { return enabled; }
        public void setEnabled(Boolean enabled) { this.enabled = enabled; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getCondition() { return condition; }
        public void setCondition(String condition) { this.condition = condition; }
        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public String getDelayUntil() { return delayUntil; }
        public void setDelayUntil(String delayUntil) { this.delayUntil = delayUntil; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }
}

