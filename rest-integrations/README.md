# rest-integrations

Idempotency-Key, Resilience4j, HMAC, ProblemDetail. Postgres + WireMock. `./mvnw -pl rest-integrations test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Idempotency-Key

Условие: [exercises/01-idempotency](exercises/01-idempotency/).

### Где решать

- Файл: `rest-integrations/src/main/java/dev/novera/trainer/rest/idempotency/PaymentApi.java`
- Класс: `PaymentService`
- Методы: `charge` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RestIntegrationTest`
- Команда: `./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest`

## 02. Таймаут, ретраи, breaker

Условие: [exercises/02-resilience4j](exercises/02-resilience4j/).

### Где решать

- Файл: `rest-integrations/src/main/java/dev/novera/trainer/rest/client/CatalogClient.java`
- Класс: `CatalogClient`
- Методы: `getProduct` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RestIntegrationTest`
- Команда: `./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest`

## 03. Подпись вебхука

Условие: [exercises/03-hmac-webhook](exercises/03-hmac-webhook/).

### Где решать

- Файл: `rest-integrations/src/main/java/dev/novera/trainer/rest/webhook/WebhookVerifier.java`
- Класс: `WebhookVerifier`
- Методы: `verify` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RestIntegrationTest`
- Команда: `./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest`

## 04. RFC 7807

Условие: [exercises/04-problem-detail](exercises/04-problem-detail/).

### Где решать

- Файл: `rest-integrations/src/main/java/dev/novera/trainer/rest/api/ApiErrors.java`
- Класс: `ApiErrors`
- Методы: `notFound` — бросает `UnsupportedOperationException("exercise")`; `conflict`, `validation` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `RestIntegrationTest`
- Команда: `./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest`
