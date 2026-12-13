# Тренажёр к собеседованиям Novera (Java backend)

Учебный репозиторий для Middle / Middle+ Java backend: Java Backend, Java/AI Engineer, Java+React, AI Product Engineer.

Каждое упражнение — маленький реалистичный кусок кода. На `main` ключевые методы бросают `UnsupportedOperationException("exercise")`: тесты красные и фиксируют поведение, включая конкурентность и базы. Задача — убрать заглушку и сделать тесты зелёными. Эталон лежит в ветке [`solutions`](https://github.com/gaegx/-novera-interview-trainer/tree/solutions) и в рабочем дереве `main` его нет.

Идентификаторы в коде — на английском. Условия, README и вопросы «почему» — на русском.

Не-Java стек (Python, LangGraph, LlamaIndex) в отдельных PDF в `docs/pdf/`. В README упражнений указаны эквиваленты, сам код — Java 21.

## Что нужно

- JDK 21
- Docker (Testcontainers: PostgreSQL, pgvector, Kafka, Redis, Adobe S3Mock)
- Образ `minio/minio` в этой среде недоступен (Docker Hub отвечает access denied). S3-упражнения ходят в S3 API через Adobe S3Mock. Тот же AWS SDK направляется на MinIO или AWS без смены кода.

Testcontainers поднят до 1.21.4: Docker Engine 29 требует API не ниже 1.44, а BOM Spring Boot 3.4.1 тянет клиент, который этого не умеет.

## Как запускать

Из корня, один модуль:

```bash
./mvnw -pl java-core test
./mvnw -pl postgres-concurrency test
./mvnw -pl security test
```

Один тест:

```bash
./mvnw -pl java-core test -Dtest=MoneyAndDirectoryTest
```

Все модули (на ветке `solutions` это зелёный прогон, на `main` тесты должны падать):

```bash
./mvnw test
```

Сравнить своё решение с эталоном:

```bash
git diff main..solutions -- java-core/src/main
```

## С чего начать

Сначала закрыть дыры, которые уже всплывали на собеседованиях:

1. `postgres-concurrency` — lost update, как он называется и три фикса
2. `spring-transactions-jpa` — self-invocation `@Transactional`, `rollbackFor`, `REQUIRES_NEW`
3. `kafka` — идемпотентный потребитель и outbox
4. `concurrency` — `ArrayList` и пул потоков, `CompletableFuture`, deadlock

Дальше приоритетный трек под вакансии с AI и дизайн систем:

5. `security` — JWT, refresh rotation, JWKS, ABAC `AuthorizationManager`, CORS/CSRF, client-credentials
6. `microservices-patterns` — оркестрация и хореография, inbox/outbox, контракт, трейс
7. `ai-agent-memory` — бюджет токенов, сжатие, semantic/episodic memory, сборка контекста, PII
8. `ai-agent-tools` — цикл инструментов, ретраи, идемпотентные side effect, реестр в духе MCP
9. `ai-rag` — чанки, cosine, pgvector, RRF, JSON модели, prompt injection, recall@k
10. `system-design-katas` — token bucket, билеты, идемпотентность и вопросы по дизайну AI-систем

Потом `rest-integrations`, `redis-cache`, `object-storage-s3`, `java-core`.

## Карта модулей и вакансий

| Модуль | Упражнений | Куда на собеседовании |
| --- | --- | --- |
| `java-core` | 5 | equals/hashCode, PECS, иммутабельность, Stream, sealed |
| `concurrency` | 6 | гонки, CF, кэш, deadlock, BlockingQueue, virtual threads |
| `spring-transactions-jpa` | 6 | транзакции, N+1, lazy, optimistic retry |
| `postgres-concurrency` | 5 | lost update, SKIP LOCKED, окна, CTE, EXPLAIN |
| `rest-integrations` | 4 | Idempotency-Key, Resilience4j, HMAC, ProblemDetail |
| `kafka` | 4 | inbox, outbox, DLT, порядок по ключу |
| `redis-cache` | 4 | cache-aside, stampede, lock+fence, rate limit |
| `object-storage-s3` | 4 | multipart, presign, хеш, сироты |
| `microservices-patterns` | 6 | saga, inbox/outbox, контракт, трейс, breaker |
| `ai-rag` | 6 | RAG offline: чанки, вектор, гибрид, eval |
| `ai-agent-memory` | 6 | память агента |
| `ai-agent-tools` | 4 | tool calling |
| `security` | 6 | JWT, JWKS, ABAC, CORS/CSRF, m2m |
| `system-design-katas` | 3 | лимитер, билеты, вопросы по дизайну |

Чеклист: [PROGRESS.md](PROGRESS.md). PDF-тетради появятся в [docs/pdf](docs/pdf/README.md).
