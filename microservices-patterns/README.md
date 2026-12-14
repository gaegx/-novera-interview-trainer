# microservices-patterns

Саги, inbox/outbox на H2 в режиме PostgreSQL, контракт, трейс, breaker. Kafka-вариант outbox — в модуле `kafka`. `./mvnw -pl microservices-patterns test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Оркестратор и компенсации

Условие: [exercises/01-orchestrated-saga](exercises/01-orchestrated-saga/).

### Где решать

- Файл: `microservices-patterns/src/main/java/dev/novera/trainer/ms/saga/SagaOrchestrator.java`
- Класс: `SagaOrchestrator`
- Методы: `run` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MicroservicePatternTest`
- Команда: `./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest`

## 02. События вместо координатора

Условие: [exercises/02-choreography](exercises/02-choreography/).

### Где решать

- Файл: `microservices-patterns/src/main/java/dev/novera/trainer/ms/choreography/ChoreographedBooking.java`
- Класс: `ChoreographedBooking`
- Методы: `place` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MicroservicePatternTest`
- Команда: `./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest`

## 03. Транзакционные входящие и исходящие

Условие: [exercises/03-inbox-outbox](exercises/03-inbox-outbox/).

### Где решать

- Файл: `microservices-patterns/src/main/java/dev/novera/trainer/ms/messaging/TransactionalMessaging.java`
- Класс: `TransactionalMessaging`
- Методы: `place` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MicroservicePatternTest`
- Команда: `./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest`

## 04. Pact-стиль

Условие: [exercises/04-contract](exercises/04-contract/).

### Где решать

- Файл: `microservices-patterns/src/main/java/dev/novera/trainer/ms/contract/ContractApplication.java`
- Класс: `ContractApplication.OrderQueryController`
- Методы: `get` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MicroservicePatternTest`
- Команда: `./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest`

## 05. traceparent между потоками

Условие: [exercises/05-trace-propagation](exercises/05-trace-propagation/).

### Где решать

- Файл: `microservices-patterns/src/main/java/dev/novera/trainer/ms/trace/TraceContext.java`
- Класс: `TraceContext`
- Методы: `wrap` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MicroservicePatternTest`
- Команда: `./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest`

## 06. Состояния breaker

Условие: [exercises/06-circuit-breaker](exercises/06-circuit-breaker/).

### Где решать

- Файл: `microservices-patterns/src/main/java/dev/novera/trainer/ms/resilience/CircuitBreaker.java`
- Класс: `CircuitBreaker`
- Методы: `call` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MicroservicePatternTest`
- Команда: `./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest`
