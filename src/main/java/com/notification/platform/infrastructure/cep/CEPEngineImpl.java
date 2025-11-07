package com.notification.platform.infrastructure.cep;

import com.notification.platform.domain.model.CEPResult;
import com.notification.platform.domain.model.CEPRule;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.service.CEPEngine;
import com.notification.platform.domain.service.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Complex Event Processing Engine Implementation
 * 
 * This engine evaluates rules using functional programming with lambdas and streams.
 * Each rule type has a dedicated evaluator function that processes notifications
 * based on the rule's condition and action.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CEPEngineImpl implements CEPEngine {
    
    private final NotificationRepository notificationRepository;
    
    /**
     * Entry point for CEP evaluation. Filters the supplied rule set, runs each evaluator lazily, and short-circuits on the
     * first rule that decides to DROP or DELAY the notification. The use of streams keeps the pipeline declarative and
     * ensures we only execute the work necessary to reach a decision.
     */
    @Override
    public CEPResult evaluate(Notification notification, List<CEPRule> rules) {
        log.debug("Evaluating CEP rules for notification: {}", notification.getId());
        
        return rules.stream()
                .filter(rule -> Boolean.TRUE.equals(rule.getEnabled()))
                .map(rule -> evaluateRule(notification, rule))
                .filter(result -> !result.isShouldProcess())
                .findFirst()
                .orElse(CEPResult.process());
    }
    
    /**
     * Dispatches to the concrete rule handler based on {@link CEPRule.RuleType}. Adding a new rule type only
     * requires extending the enum and providing an evaluator, leaving the rest of the pipeline untouched.
     */
    private CEPResult evaluateRule(Notification notification, CEPRule rule) {
        log.debug("Evaluating rule: {} for notification: {}", rule.getName(), notification.getId());
        
        return switch (rule.getType()) {
            case RATE_LIMIT -> evaluateRateLimitRule(notification, rule);
            case ROUTING -> evaluateRoutingRule(notification, rule);
            case DEDUPLICATION -> evaluateDeduplicationRule(notification, rule);
            case ENRICHMENT -> evaluateEnrichmentRule(notification, rule);
        };
    }
    
    /**
     * Rate Limiting Rule: Only send notifications to users who have not received 
     * more than 3 messages in the last hour
     * 
     * Uses streams to count notifications matching the criteria
     */
    /**
     * Counts how many notifications of the same user/channel were sent within the past hour and drops the current
     * one if the business threshold is exceeded. This leverages repository queries plus stream filtering to ensure
     * only meaningful statuses contribute to the rate calculation.
     */
    private CEPResult evaluateRateLimitRule(Notification notification, CEPRule rule) {
        Instant oneHourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
        
        // Use streams to filter and count notifications
        long count = notificationRepository
                .findByUserIdAndChannel(notification.getUserId(), 
                                       notification.getChannel().name(), 
                                       oneHourAgo)
                .stream()
                .filter(n -> n.getStatus() != com.notification.platform.domain.model.NotificationStatus.DROPPED)
                .count();
        
        if (count >= 3) {
            return CEPResult.drop(String.format("Rate limit exceeded: %d messages in last hour", count));
        }
        
        return CEPResult.process();
    }
    
    /**
     * Routing Rule: If user's location is PHILIPPINES and it's between 10PM-6AM, 
     * delay notification until morning
     * 
     * Uses lambda expressions for time-based condition evaluation
     */
    /**
     * Determines whether quiet-hour deferral rules apply to the notification. If the user's country is PHILIPPINES and
     * the Manila-local time falls within quiet hours we compute the next 06:00 window and return a DELAY result so the
     * processor updates the schedule accordingly.
     */
    private CEPResult evaluateRoutingRule(Notification notification, CEPRule rule) {
        Predicate<LocalTime> isQuietHours = time -> time.getHour() >= 22 || time.getHour() < 6;
        
        if ("PHILIPPINES".equalsIgnoreCase(notification.getCountry())) {
            LocalTime currentTime = LocalTime.now(ZoneId.of("Asia/Manila"));
            
            if (isQuietHours.test(currentTime)) {
                // Calculate delay until 6 AM
                Instant delayUntil = calculateDelayUntil(6, 0);
                return CEPResult.delay(delayUntil, 
                    String.format("Quiet hours in PHILIPPINES: delaying until %s", delayUntil));
            }
        }
        
        return CEPResult.process();
    }
    
    /**
     * Deduplication Rule: Suppress identical messages sent to the same user 
     * within 5 minutes
     * 
     * Uses streams to find duplicate messages
     */
    /**
     * Guards against duplicate content blasts by scanning recent notifications for the same user/message combination
     * within a five-minute window. Stream short-circuiting via {@link java.util.stream.Stream#anyMatch} lets us stop as
     * soon as we encounter a conflicting record.
     */
    private CEPResult evaluateDeduplicationRule(Notification notification, CEPRule rule) {
        Instant fiveMinutesAgo = Instant.now().minus(5, ChronoUnit.MINUTES);
        
        // Use streams to find duplicates
        boolean hasDuplicate = notificationRepository
                .findByUserIdAndMessage(notification.getUserId(), 
                                       notification.getMessage(), 
                                       fiveMinutesAgo)
                .stream()
                .anyMatch(n -> n.getStatus() != com.notification.platform.domain.model.NotificationStatus.DROPPED
                        && !n.getId().equals(notification.getId()));
        
        if (hasDuplicate) {
            return CEPResult.drop("Duplicate message detected within 5 minutes");
        }
        
        return CEPResult.process();
    }
    
    /**
     * Enrichment Rule: Placeholder for future enrichment logic
     */
    /**
     * Placeholder for future enrichment logic. This hook exists so we can inject user profile augmentation or
     * context derivation before subsequent rules execute.
     */
    private CEPResult evaluateEnrichmentRule(Notification notification, CEPRule rule) {
        // Future: Enrich notification with user profile data
        // For now, just process
        return CEPResult.process();
    }
    
    /**
     * Helper method to calculate delay until specific hour
     * Uses functional approach with streams for date calculations
     */
    /**
     * Computes the absolute {@link Instant} representing the next occurrence of a target local time in the Manila timezone.
     * Used by routing rules to push notifications to the following morning window.
     */
    private Instant calculateDelayUntil(int hour, int minute) {
        Instant now = Instant.now();
        LocalTime targetTime = LocalTime.of(hour, minute);
        LocalTime currentTime = LocalTime.now(ZoneId.of("Asia/Manila"));
        
        if (currentTime.isBefore(targetTime)) {
            // Delay until today
            return now.plusSeconds(ChronoUnit.SECONDS.between(currentTime, targetTime));
        } else {
            // Delay until tomorrow
            return now.plusSeconds(ChronoUnit.SECONDS.between(currentTime, targetTime.plusHours(24)));
        }
    }
}

