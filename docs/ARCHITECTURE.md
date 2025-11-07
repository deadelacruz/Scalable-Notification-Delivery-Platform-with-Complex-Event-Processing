# Architecture Document

## Overview

The Notification Delivery Platform is designed using Clean Architecture principles, ensuring separation of concerns, testability, and maintainability. The system processes notifications asynchronously with Complex Event Processing (CEP) capabilities.

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                    Presentation Layer                        │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Notification │  │   Web        │  │   Static     │      │
│  │ Controller   │  │   Controller │  │   Resources │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                    Application Layer                         │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Notification │  │ Notification │  │   CEP Rule   │      │
│  │   Service    │  │  Processor   │  │   Service    │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Notification │  │   Retry      │  │  Gateway     │      │
│  │ Queue Service│  │   Service    │  │  Resolver    │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                      Domain Layer                            │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Notification │  │   Channel    │  │  CEP Rule    │      │
│  │   Entity     │  │   Enum       │  │   Entity     │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Notification │  │   CEP        │  │  Notification │      │
│  │  Repository  │  │   Engine     │  │   Gateway    │      │
│  │  Interface   │  └──────────────┘  │  Interface   │      │
│  └──────────────┘                     └──────────────┘      │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                 Infrastructure Layer                         │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Notification │  │   CEP        │  │  Email       │      │
│  │ Repository   │  │   Engine     │  │  Gateway     │      │
│  │  Impl (JPA)  │  │   Impl       │  └──────────────┘      │
│  └──────────────┘  └──────────────┘  ┌──────────────┐      │
│  ┌──────────────┐  ┌──────────────┐  │  SMS         │      │
│  │ Notification │  │   CEP Rule    │  │  Gateway     │      │
│  │   Worker     │  │   Repository │  └──────────────┘      │
│  └──────────────┘  └──────────────┘                        │
└─────────────────────────────────────────────────────────────┘
```

## Component Details

### Presentation Layer

**Responsibility**: Handle HTTP requests and serve web UI

- `NotificationController`: REST API endpoints
- `WebController`: Serves static web pages
- Static resources: HTML, CSS, JavaScript

### Application Layer

**Responsibility**: Orchestrate use cases and coordinate domain services

- `NotificationService`: Creates notifications and manages status
- `NotificationProcessor`: Processes queued notifications through CEP and gateways
- `NotificationQueueService`: Manages in-memory queue
- `RetryService`: Handles retry logic with exponential backoff
- `CEPRuleService`: Loads and manages CEP rules

### Domain Layer

**Responsibility**: Core business logic and entities

- `Notification`: Core entity with business methods
- `Channel`, `NotificationStatus`: Value objects
- `CEPRule`, `CEPResult`: CEP domain models
- Interfaces: `NotificationRepository`, `CEPEngine`, `NotificationGateway`

### Infrastructure Layer

**Responsibility**: External integrations and technical implementations

- `NotificationRepositoryImpl`: JPA-based persistence
- `CEPEngineImpl`: Rule evaluation using lambdas and streams
- `EmailGateway`, `SMSGateway`: Mock notification gateways
- `NotificationWorker`: Background worker threads

## Data Flow

### Notification Creation Flow

```
1. Client → POST /api/notifications
2. NotificationController → NotificationService
3. NotificationService → Domain: Notification.create()
4. NotificationService → Repository.save()
5. NotificationService → QueueService.enqueue()
6. Response → Client
```

### Notification Processing Flow

```
1. NotificationWorker → QueueService.dequeue()
2. NotificationWorker → NotificationProcessor.process()
3. NotificationProcessor → CEPEngine.evaluate()
4. CEPEngine → Evaluate rules using streams
5. If passed → NotificationProcessor → Gateway.send()
6. Update status → Repository.save()
```

## Queue vs Synchronous Decision

### Why Asynchronous Queue?

**Benefits:**
- **Scalability**: Decouples request handling from processing
- **Resilience**: Failed notifications can be retried without blocking
- **Performance**: API responds immediately, processing happens in background
- **Rate Control**: Queue acts as buffer during traffic spikes

**Trade-offs:**
- Added complexity
- Eventual consistency (status updates are async)
- Need for status polling

### Alternative: Synchronous Processing

Would be simpler but:
- Blocks HTTP threads during gateway calls
- No retry mechanism without blocking
- Poor scalability under load

## Scaling Plan (10K TPS)

### Current Limitations

1. **In-memory Queue**: Single instance, lost on restart
2. **H2 Database**: In-memory, not suitable for production
3. **Single Instance**: No horizontal scaling

### Scaling Strategy

#### Phase 1: Distributed Queue
- Replace in-memory queue with RabbitMQ or Kafka
- Enable multiple worker instances
- Add message persistence

#### Phase 2: Production Database
- Migrate to PostgreSQL/MySQL
- Add connection pooling
- Implement read replicas for status queries

#### Phase 3: Caching Layer
- Redis for CEP state (rate limiting counters)
- Cache user profiles for enrichment
- Reduce database load

#### Phase 4: Horizontal Scaling
- Deploy multiple API instances behind load balancer
- Scale workers independently
- Use distributed locks for scheduled jobs

#### Phase 5: Monitoring & Observability
- Distributed tracing (Zipkin/Jaeger)
- Metrics collection (Prometheus)
- Centralized logging (ELK stack)

## Failure Scenarios

### 1. Gateway Failure

**Scenario**: Email/SMS gateway is down

**Handling**:
- Gateway throws exception
- NotificationProcessor catches exception
- RetryService schedules retry with exponential backoff
- After max retries, notification marked as FAILED

**Code**:
```java
try {
    boolean success = gateway.send(notification);
    if (!success) {
        handleFailure(notification, "Gateway returned failure");
    }
} catch (Exception e) {
    handleFailure(notification, e.getMessage());
}
```

### 2. Database Failure

**Scenario**: Database connection lost

**Handling**:
- Queue continues to hold notifications
- Workers retry database operations
- On recovery, queued notifications are processed
- Status eventually synchronized

### 3. Worker Failure

**Scenario**: Worker thread crashes

**Handling**:
- Other worker threads continue processing
- Failed notification remains in queue
- New worker can pick up notification
- Application restart reinitializes workers

### 4. CEP Rule Evaluation Failure

**Scenario**: Rule evaluation throws exception

**Handling**:
- Exception caught in NotificationProcessor
- Notification marked as FAILED
- Error logged for investigation
- Rule can be disabled in config

### 5. Queue Overflow

**Scenario**: Queue fills up faster than workers can process

**Handling**:
- Queue has bounded capacity (LinkedBlockingQueue)
- Enqueue operation blocks when full
- API requests wait until space available
- Consider: Add circuit breaker, reject requests, or scale workers

## Technology Justification

### Java 21
- **Virtual Threads**: Better concurrency for I/O-bound operations
- **Pattern Matching**: Cleaner code in CEP engine
- **Records**: Immutable data structures for DTOs
- **Streams API**: Functional processing for CEP rules

### Spring Boot 3.3
- **Mature Framework**: Battle-tested, extensive ecosystem
- **Dependency Injection**: Enables Clean Architecture
- **Auto-configuration**: Reduces boilerplate
- **Actuator**: Built-in monitoring endpoints

### H2 Database
- **Development**: Fast, no setup required
- **Testing**: Easy to reset state
- **Migration Path**: Easy to switch to PostgreSQL/MySQL

### Gradle 9.1
- **Performance**: Faster builds than Maven
- **Flexibility**: Better for complex builds
- **Kotlin DSL**: Type-safe build scripts

### In-memory Queue
- **Simplicity**: No external dependencies for development
- **Sufficient**: For MVP and testing
- **Migration**: Easy to replace with RabbitMQ/Kafka

## SOLID Principles Application

### Single Responsibility Principle (SRP)
- Each class has one reason to change
- `NotificationService`: Only handles notification creation
- `NotificationProcessor`: Only handles processing logic
- `CEPEngine`: Only handles rule evaluation

### Open/Closed Principle (OCP)
- Open for extension, closed for modification
- New gateways: Implement `NotificationGateway` interface
- New CEP rules: Add to `rules-config.json`, extend `CEPEngineImpl`

### Liskov Substitution Principle (LSP)
- Subtypes must be substitutable for base types
- All `NotificationGateway` implementations are interchangeable
- Repository implementations follow interface contract

### Interface Segregation Principle (ISP)
- Clients shouldn't depend on unused interfaces
- Separate interfaces: `NotificationRepository`, `CEPRuleRepository`, `NotificationGateway`

### Dependency Inversion Principle (DIP)
- Depend on abstractions, not concretions
- Application layer depends on domain interfaces
- Infrastructure implements domain interfaces

## Clean Architecture Benefits

1. **Testability**: Each layer can be tested independently
2. **Maintainability**: Changes isolated to specific layers
3. **Flexibility**: Easy to swap implementations (e.g., database, queue)
4. **Independence**: Business logic independent of frameworks
5. **Use Case Focus**: Application layer clearly defines use cases

