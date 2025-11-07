# Complex Event Processing (CEP) Engine Documentation

## Overview

The CEP Engine is a lightweight, in-memory rule evaluation system that processes notifications based on configurable rules. It uses **Java streams and lambda expressions** for efficient, functional rule evaluation.

## Architecture

```
┌─────────────────────────────────────────┐
│         NotificationProcessor           │
│  (Triggers CEP evaluation)              │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│            CEPRuleService                │
│  (Loads enabled rules from config)       │
└─────────────────────────────────────────┐
                    ↓
┌─────────────────────────────────────────┐
│            CEPEngineImpl                 │
│  (Evaluates rules using streams)        │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│         Rule Evaluators                 │
│  (Rate Limit, Routing, Deduplication)    │
└─────────────────────────────────────────┘
```

## How It Works

### 1. Rule Loading

Rules are loaded from `rules-config.json` at application startup:

```java
// CEPRuleRepositoryImpl loads rules
RulesConfig config = objectMapper.readValue(
    rulesConfig.getInputStream(), 
    RulesConfig.class
);

// Convert to domain objects using streams
cachedRules = Arrays.stream(config.getRules())
    .map(this::mapToCEPRule)
    .collect(Collectors.toList());
```

### 2. Rule Evaluation Flow

When a notification is processed:

```java
// 1. Get enabled rules
List<CEPRule> rules = ruleService.getEnabledRules();

// 2. Evaluate using streams
CEPResult result = cepEngine.evaluate(notification, rules);

// 3. Process result
if (!result.isShouldProcess()) {
    handleCEPResult(notification, result);
}
```

### 3. Stream-Based Evaluation

The engine uses **Java streams** to evaluate rules efficiently:

```java
return rules.stream()
    .filter(rule -> Boolean.TRUE.equals(rule.getEnabled()))
    .map(rule -> evaluateRule(notification, rule))
    .filter(result -> !result.isShouldProcess())
    .findFirst()
    .orElse(CEPResult.process());
```

**Benefits:**
- **Lazy Evaluation**: Rules evaluated only when needed
- **Short-circuit**: Stops at first rule that drops/delays
- **Functional**: Immutable, side-effect-free operations

## Rule Types

### 1. Rate Limiting Rule

**Purpose**: Limit notifications to 3 per hour per user per channel

**Implementation**:
```java
private CEPResult evaluateRateLimitRule(Notification notification, CEPRule rule) {
    Instant oneHourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
    
    // Use streams to filter and count
    long count = notificationRepository
        .findByUserIdAndChannel(userId, channel, oneHourAgo)
        .stream()
        .filter(n -> n.getStatus() != NotificationStatus.DROPPED)
        .count();
    
    if (count >= 3) {
        return CEPResult.drop("Rate limit exceeded");
    }
    
    return CEPResult.process();
}
```

**Stream Operations Used**:
- `stream()`: Convert list to stream
- `filter()`: Exclude dropped notifications
- `count()`: Count matching notifications

### 2. Time-Based Routing Rule

**Purpose**: Delay notifications for PHILIPPINES users during quiet hours (10PM-6AM)

**Implementation**:
```java
private CEPResult evaluateRoutingRule(Notification notification, CEPRule rule) {
    // Lambda expression for time condition
    Predicate<LocalTime> isQuietHours = time -> 
        time.getHour() >= 22 || time.getHour() < 6;
    
    if ("PHILIPPINES".equalsIgnoreCase(notification.getCountry())) {
        LocalTime currentTime = LocalTime.now(ZoneId.of("Asia/Manila"));
        
        if (isQuietHours.test(currentTime)) {
            Instant delayUntil = calculateDelayUntil(6, 0);
            return CEPResult.delay(delayUntil, "Quiet hours");
        }
    }
    
    return CEPResult.process();
}
```

**Lambda Expressions Used**:
- `Predicate<LocalTime>`: Functional interface for time condition
- `isQuietHours.test()`: Lambda-based condition evaluation

### 3. Deduplication Rule

**Purpose**: Suppress identical messages within 5 minutes

**Implementation**:
```java
private CEPResult evaluateDeduplicationRule(Notification notification, CEPRule rule) {
    Instant fiveMinutesAgo = Instant.now().minus(5, ChronoUnit.MINUTES);
    
    // Use streams to find duplicates
    boolean hasDuplicate = notificationRepository
        .findByUserIdAndMessage(userId, message, fiveMinutesAgo)
        .stream()
        .anyMatch(n -> 
            n.getStatus() != NotificationStatus.DROPPED &&
            !n.getId().equals(notification.getId())
        );
    
    if (hasDuplicate) {
        return CEPResult.drop("Duplicate message");
    }
    
    return CEPResult.process();
}
```

**Stream Operations Used**:
- `stream()`: Convert to stream
- `anyMatch()`: Short-circuit if duplicate found
- Lambda predicate: Complex matching condition

## Rule Configuration

Rules are defined in `rules-config.json`:

```json
{
  "rules": [
    {
      "id": "rate-limit-rule",
      "name": "Rate Limiting Rule",
      "enabled": true,
      "type": "RATE_LIMIT",
      "condition": "count(channel, window: 1h) > 3",
      "action": "DROP",
      "description": "Limit to 3 messages per hour"
    },
    {
      "id": "time-based-routing-rule",
      "name": "Time-Based Routing",
      "enabled": true,
      "type": "ROUTING",
      "condition": "user.country == 'PHILIPPINES' && (now().hour >= 22 || now().hour < 6)",
      "action": "DELAY",
      "delayUntil": "06:00",
      "description": "Delay during quiet hours"
    },
    {
      "id": "deduplication-rule",
      "name": "Deduplication",
      "enabled": true,
      "type": "DEDUPLICATION",
      "condition": "dup(message, window: 5m)",
      "action": "DROP",
      "description": "Suppress duplicates within 5 minutes"
    }
  ]
}
```

## Extending the CEP Engine

### Adding a New Rule Type

1. **Add Rule Type Enum**:
```java
public enum RuleType {
    RATE_LIMIT,
    ROUTING,
    DEDUPLICATION,
    ENRICHMENT,
    NEW_RULE_TYPE  // Add here
}
```

2. **Implement Evaluator**:
```java
private CEPResult evaluateNewRuleType(Notification notification, CEPRule rule) {
    // Use streams and lambdas for evaluation
    boolean shouldDrop = someCondition
        .stream()
        .filter(condition -> /* lambda predicate */)
        .anyMatch(/* lambda */);
    
    return shouldDrop ? 
        CEPResult.drop("Reason") : 
        CEPResult.process();
}
```

3. **Add to Switch Statement**:
```java
return switch (rule.getType()) {
    case RATE_LIMIT -> evaluateRateLimitRule(notification, rule);
    case ROUTING -> evaluateRoutingRule(notification, rule);
    case DEDUPLICATION -> evaluateDeduplicationRule(notification, rule);
    case NEW_RULE_TYPE -> evaluateNewRuleType(notification, rule);  // Add here
    // ...
};
```

4. **Add Rule to Config**:
```json
{
  "id": "new-rule",
  "type": "NEW_RULE_TYPE",
  "enabled": true,
  "condition": "...",
  "action": "DROP"
}
```

## Performance Considerations

### Stream Optimization

- **Lazy Evaluation**: Rules evaluated only when needed
- **Short-circuit**: `findFirst()` stops after first match
- **Parallel Streams**: Can be used for independent rules (future enhancement)

### State Management

Currently, state is managed through:
- **Repository Queries**: Historical data for rate limiting/deduplication
- **In-memory**: No external state store

**Future Enhancement**: Use Redis for:
- Rate limiting counters
- Deduplication cache
- Distributed state

## Testing

### Unit Tests

```java
@Test
void testRateLimitRule_ShouldDrop_WhenExceedsLimit() {
    // Setup
    when(repository.findByUserIdAndChannel(...))
        .thenReturn(List.of(/* 3 notifications */));
    
    // Execute
    CEPResult result = cepEngine.evaluate(notification, rules);
    
    // Verify
    assertThat(result.isShouldProcess()).isFalse();
    assertThat(result.getAction()).isEqualTo("DROP");
}
```

## Lambda and Stream Highlights

### Functional Programming Patterns

1. **Predicate Lambdas**:
```java
Predicate<LocalTime> isQuietHours = time -> 
    time.getHour() >= 22 || time.getHour() < 6;
```

2. **Stream Filtering**:
```java
.stream()
.filter(n -> n.getStatus() != NotificationStatus.DROPPED)
```

3. **Stream Mapping**:
```java
.map(rule -> evaluateRule(notification, rule))
```

4. **Stream Reduction**:
```java
.count()
.anyMatch(condition)
.findFirst()
```

5. **Method References** (future):
```java
.map(this::mapToCEPRule)
```

## Future Enhancements

1. **Rule DSL**: Custom language for rule definition
2. **Distributed State**: Redis for rate limiting counters
3. **Rule Versioning**: Support multiple rule versions
4. **A/B Testing**: Enable/disable rules per user segment
5. **Performance Metrics**: Track rule evaluation time
6. **Parallel Evaluation**: Use parallel streams for independent rules

