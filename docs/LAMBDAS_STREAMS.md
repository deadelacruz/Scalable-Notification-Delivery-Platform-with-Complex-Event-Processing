# Lambda Expressions and Streams Usage

This document highlights the extensive use of **lambda expressions** and **Java Streams API** throughout the codebase, demonstrating functional programming patterns in the Notification Delivery Platform.

## Overview

The codebase leverages Java's functional programming features to create clean, readable, and efficient code. Lambdas and streams are used extensively in:

1. **CEP Engine**: Rule evaluation and filtering
2. **Repository Layer**: Data transformation and filtering
3. **Worker Threads**: Parallel processing initialization
4. **Service Layer**: Data mapping and transformation

## Key Examples

### 1. CEP Engine - Rule Evaluation with Streams

**Location**: `CEPEngineImpl.evaluate()`

```java
return rules.stream()
    .filter(rule -> Boolean.TRUE.equals(rule.getEnabled()))
    .map(rule -> evaluateRule(notification, rule))
    .filter(result -> !result.isShouldProcess())
    .findFirst()
    .orElse(CEPResult.process());
```

**Features**:
- **Stream Pipeline**: Chain of operations
- **Lambda Predicate**: `rule -> Boolean.TRUE.equals(rule.getEnabled())`
- **Method Mapping**: `rule -> evaluateRule(notification, rule)`
- **Short-circuit**: `findFirst()` stops after first match
- **Default Value**: `orElse()` provides fallback

### 2. Rate Limiting - Counting with Streams

**Location**: `CEPEngineImpl.evaluateRateLimitRule()`

```java
long count = notificationRepository
    .findByUserIdAndChannel(userId, channel, oneHourAgo)
    .stream()
    .filter(n -> n.getStatus() != NotificationStatus.DROPPED)
    .count();
```

**Features**:
- **Stream Conversion**: List to stream
- **Lambda Filter**: Excludes dropped notifications
- **Terminal Operation**: `count()` aggregates results

### 3. Deduplication - Finding Duplicates with Streams

**Location**: `CEPEngineImpl.evaluateDeduplicationRule()`

```java
boolean hasDuplicate = notificationRepository
    .findByUserIdAndMessage(userId, message, fiveMinutesAgo)
    .stream()
    .anyMatch(n -> 
        n.getStatus() != NotificationStatus.DROPPED &&
        !n.getId().equals(notification.getId())
    );
```

**Features**:
- **Lambda Predicate**: Complex condition in `anyMatch()`
- **Short-circuit**: Stops at first match
- **Boolean Logic**: Combines multiple conditions

### 4. Time-Based Routing - Lambda Predicate

**Location**: `CEPEngineImpl.evaluateRoutingRule()`

```java
Predicate<LocalTime> isQuietHours = time -> 
    time.getHour() >= 22 || time.getHour() < 6;

if (isQuietHours.test(currentTime)) {
    // Delay notification
}
```

**Features**:
- **Functional Interface**: `Predicate<LocalTime>`
- **Lambda Expression**: Time condition evaluation
- **Reusable**: Predicate can be tested independently

### 5. Repository - Domain Mapping with Streams

**Location**: `NotificationRepositoryImpl`

```java
return jpaRepository.findByUserIdAndChannel(userId, channel, since)
    .stream()
    .map(NotificationEntity::toDomain)
    .collect(Collectors.toList());
```

**Features**:
- **Method Reference**: `NotificationEntity::toDomain`
- **Stream Mapping**: Entity to domain conversion
- **Collector**: Converts stream back to list

### 6. Worker Thread Initialization - Parallel Processing

**Location**: `NotificationWorker.run()`

```java
IntStream.range(0, workerThreads)
    .forEach(i -> executorService.submit(() -> processNotifications()));
```

**Features**:
- **IntStream**: Range of integers
- **Lambda forEach**: Iterates over range
- **Nested Lambda**: `() -> processNotifications()` for thread task
- **Functional Initialization**: Clean parallel setup

### 7. Scheduled Notifications - Filtering with Streams

**Location**: `ScheduledNotificationProcessor.processScheduledNotifications()`

```java
scheduled.stream()
    .filter(n -> n.getScheduleAt().isBefore(now) || n.getScheduleAt().equals(now))
    .filter(n -> n.getStatus() == NotificationStatus.QUEUED || 
                n.getStatus() == NotificationStatus.DELAYED)
    .forEach(notification -> {
        notification.setStatus(NotificationStatus.QUEUED);
        repository.save(notification);
        queueService.enqueue(notification);
    });
```

**Features**:
- **Chained Filters**: Multiple conditions
- **Lambda forEach**: Side-effect operation
- **Complex Predicates**: Multiple status checks

### 8. CEP Rule Loading - Stream Mapping

**Location**: `CEPRuleRepositoryImpl.loadRules()`

```java
cachedRules = Arrays.stream(config.getRules())
    .map(this::mapToCEPRule)
    .collect(Collectors.toList());
```

**Features**:
- **Array Stream**: Convert array to stream
- **Method Reference**: `this::mapToCEPRule`
- **Collector**: Build list from stream

### 9. Gateway Resolution - Stream Filtering

**Location**: `NotificationGatewayResolver.resolve()`

```java
return gateways.stream()
    .filter(gateway -> gateway.supports(channel))
    .findFirst()
    .orElseThrow(() -> new RuntimeException("No gateway found for channel: " + channel));
```

**Features**:
- **Stream Filtering**: Find matching gateway
- **Lambda Predicate**: `gateway -> gateway.supports(channel)`
- **Exception Supplier**: Lambda for exception creation

### 10. Frontend JavaScript - Functional Patterns

**Location**: `app.js`

```javascript
// Statistics calculation using reduce
const stats = notifications.reduce((acc, n) => {
    acc.total++;
    acc[n.status.toLowerCase()] = (acc[n.status.toLowerCase()] || 0) + 1;
    return acc;
}, { total: 0, sent: 0, queued: 0, failed: 0 });

// Notification rendering using map
const html = notifications
    .map(notification => createNotificationCard(notification))
    .join('');
```

**Features**:
- **Array.reduce()**: Aggregation pattern
- **Array.map()**: Transformation pattern
- **Arrow Functions**: Modern JavaScript lambdas

## Benefits of Using Lambdas and Streams

### 1. **Readability**
- Declarative code that reads like business logic
- Less boilerplate than imperative loops
- Self-documenting operations

### 2. **Performance**
- Lazy evaluation: Operations only execute when needed
- Short-circuit: Stops processing when result found
- Potential for parallel processing

### 3. **Maintainability**
- Functional style reduces side effects
- Easier to test individual operations
- Composable operations

### 4. **Type Safety**
- Compile-time checking
- IDE support for autocomplete
- Clear type inference

## Stream Operations Used

### Intermediate Operations
- `filter()`: Select elements matching predicate
- `map()`: Transform elements
- `flatMap()`: Flatten nested structures (future use)

### Terminal Operations
- `collect()`: Accumulate into collection
- `count()`: Count elements
- `findFirst()`: Get first element
- `anyMatch()`: Check if any element matches
- `forEach()`: Perform side effect

## Lambda Patterns

### 1. **Predicate Lambdas**
```java
Predicate<LocalTime> isQuietHours = time -> 
    time.getHour() >= 22 || time.getHour() < 6;
```

### 2. **Function Lambdas**
```java
.map(rule -> evaluateRule(notification, rule))
```

### 3. **Supplier Lambdas**
```java
.orElseThrow(() -> new RuntimeException("No gateway found"))
```

### 4. **Consumer Lambdas**
```java
.forEach(notification -> queueService.enqueue(notification))
```

### 5. **Method References**
```java
.map(NotificationEntity::toDomain)
.map(this::mapToCEPRule)
```

## Performance Considerations

### Lazy Evaluation
Streams are lazy - operations don't execute until terminal operation:
```java
rules.stream()
    .filter(rule -> rule.isEnabled())  // Not executed yet
    .map(rule -> evaluate(rule))       // Not executed yet
    .findFirst();                       // Now everything executes
```

### Short-circuit Behavior
Operations stop early when result is known:
```java
.stream()
.anyMatch(n -> n.isDuplicate())  // Stops at first match
```

### Parallel Streams (Future Enhancement)
For independent operations:
```java
rules.parallelStream()
    .map(rule -> evaluate(rule))
    .collect(Collectors.toList());
```

## Best Practices Applied

1. **Use Method References**: When lambda just calls a method
2. **Keep Lambdas Simple**: Complex logic in separate methods
3. **Prefer Streams**: Over imperative loops for collections
4. **Use Appropriate Collectors**: For different collection types
5. **Leverage Short-circuit**: For performance optimization

## Code Statistics

- **Stream Operations**: 15+ instances
- **Lambda Expressions**: 20+ instances
- **Method References**: 5+ instances
- **Functional Interfaces**: Predicate, Function, Supplier, Consumer

## Conclusion

The codebase demonstrates extensive use of modern Java functional programming features, making the code:
- More readable and maintainable
- More efficient with lazy evaluation
- More testable with pure functions
- More expressive with declarative style

This functional approach aligns with Clean Architecture principles by keeping business logic pure and side-effect-free where possible.

