# spring-transactions-jpa

Реальный PostgreSQL в Testcontainers, `open-in-view=false`. `./mvnw -pl spring-transactions-jpa test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Self-invocation и откат

Условие: [exercises/01-self-invocation](exercises/01-self-invocation/).

### Где решать

- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/OrderPlacementService.java`
- Класс: `OrderPlacementService`
- Методы: `place` — бросает `UnsupportedOperationException("exercise")`
- Тест: `JpaBehaviorTest`
- Команда: `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`

## 02. Checked exception

Условие: [exercises/02-rollback-for](exercises/02-rollback-for/).

### Где решать

- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/TransferService.java`
- Класс: `TransferService`
- Методы: `withdraw` — бросает `UnsupportedOperationException("exercise")`
- Тест: `JpaBehaviorTest`
- Команда: `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`

## 03. REQUIRES_NEW

Условие: [exercises/03-requires-new](exercises/03-requires-new/).

### Где решать

- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/PaymentService.java`
- Класс: `PaymentService`
- Методы: `pay` — бросает `UnsupportedOperationException("exercise")`
- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/AuditService.java`
- Класс: `AuditService`
- Методы: `record` — бросает `UnsupportedOperationException("exercise")`
- Тест: `JpaBehaviorTest`
- Команда: `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`

## 04. Счётчик запросов

Условие: [exercises/04-n-plus-one](exercises/04-n-plus-one/).

### Где решать

- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/CatalogQuery.java`
- Класс: `CatalogQuery`
- Методы: `itemNamesByOrder` — бросает `UnsupportedOperationException("exercise")`
- Тест: `JpaBehaviorTest`
- Команда: `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`

## 05. DTO внутри сессии

Условие: [exercises/05-lazy-initialization](exercises/05-lazy-initialization/).

### Где решать

- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/OrderViewService.java`
- Класс: `OrderViewService`
- Методы: `view` — бросает `UnsupportedOperationException("exercise")`
- Тест: `JpaBehaviorTest`
- Команда: `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`

## 06. @Version и повтор

Условие: [exercises/06-optimistic-retry](exercises/06-optimistic-retry/).

### Где решать

- Файл: `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/BalanceService.java`
- Класс: `BalanceService`
- Методы: `deposit` — бросает `UnsupportedOperationException("exercise")`
- Тест: `JpaBehaviorTest`
- Команда: `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`
