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

Какое упражнение в каком файле менять: [EXERCISES.md](EXERCISES.md). В README каждого модуля у упражнения есть блок «Где решать».

Все модули (на ветке `solutions` это зелёный прогон, на `main` тесты должны падать):

```bash
./mvnw test
```

Сравнить своё решение с эталоном:

```bash
git diff main..solutions -- java-core/src/main
```

## С чего начать

Сначала форматы, которых на собеседовании Middle Java часто ждут отдельной секцией, а в тренажёре их не было:

1. `algorithms` — live coding Easy/Medium: два указателя, окно, хеш, стек, интервалы, список, дерево и BFS, QuickSelect, LRU, кольцевой буфер, ограниченная очередь. Тетрадь: [docs/src/21-algorithms-livecoding.md](docs/src/21-algorithms-livecoding.md)
2. `code-review` — найти и исправить проблемы в сервисе перевода (деньги, идемпотентность, транзакция, гонка), затем суточный лимит
3. `sql-practice` — восемь запросов с нуля на PostgreSQL: пустые группы, вторая зарплата, окно, топ-N, острова, антисоединение

Дальше дыры, которые уже всплывали на собеседованиях:

4. `postgres-concurrency` — lost update, как он называется и три фикса
5. `spring-transactions-jpa` — self-invocation `@Transactional`, `rollbackFor`, `REQUIRES_NEW`
6. `kafka` — идемпотентный потребитель и outbox
7. `concurrency` — `ArrayList` и пул потоков, `CompletableFuture`, deadlock

Дальше приоритетный трек под вакансии с AI и дизайн систем:

8. `security` — JWT, refresh rotation, JWKS, ABAC `AuthorizationManager`, CORS/CSRF, client-credentials
9. `microservices-patterns` — оркестрация и хореография, inbox/outbox, контракт, трейс
10. `ai-agent-memory` — бюджет токенов, сжатие, semantic/episodic memory, сборка контекста, PII
11. `ai-agent-tools` — цикл инструментов, ретраи, идемпотентные side effect, реестр в духе MCP
12. `ai-rag` — чанки, cosine, pgvector, RRF, JSON модели, prompt injection, recall@k
13. `system-design-katas` — token bucket, билеты, идемпотентность и вопросы по дизайну AI-систем

Потом `rest-integrations`, `redis-cache`, `object-storage-s3`, `java-core`.

## Карта модулей и вакансий

| Модуль | Упражнений | Куда на собеседовании |
| --- | --- | --- |
| `algorithms` | 24 | live coding: окно, хеш, стек, граф, LRU |
| `code-review` | 2 | ревью сервиса перевода и доработка лимитом |
| `sql-practice` | 8 | SQL с нуля: JOIN, окно, топ-N, острова |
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

Чеклист: [PROGRESS.md](PROGRESS.md).

## PDF-тетради

Оглавление: [docs/pdf/00-index.pdf](docs/pdf/00-index.pdf). Исходники тех же тетрадей лежат в [docs/src](docs/src). Каждый блок с задачами начинается с раздела «Теория коротко», а разборы ответов идут по шагам. Блок 20 — теория по базам данных, без задач. Блок 21 — алгоритмы и live coding, пока только Markdown.

1. [Java Core и коллекции](docs/pdf/01-java-core.pdf)
2. [Многопоточность](docs/pdf/02-concurrency.pdf)
3. [JVM и сборка мусора](docs/pdf/03-jvm-gc.pdf)
4. [Spring Core и Boot](docs/pdf/04-spring-core-boot.pdf)
5. [Транзакции, JPA, Hibernate](docs/pdf/05-transactions-jpa.pdf)
6. [SQL и PostgreSQL](docs/pdf/06-sql-postgresql.pdf)
7. [REST, интеграции, идемпотентность, ретраи](docs/pdf/07-rest-integrations.pdf)
8. [Тестирование](docs/pdf/08-testing.pdf)
9. [Kafka, RabbitMQ, Redis Streams](docs/pdf/09-messaging-kafka-rabbit.pdf)
10. [Кэширование и Redis](docs/pdf/10-caching-redis.pdf)
11. [Объектные хранилища (S3, MinIO)](docs/pdf/11-object-storage-s3.pdf)
12. [Микросервисы и распределённые системы](docs/pdf/12-microservices.pdf)
13. [System Design, в том числе системы с AI](docs/pdf/13-system-design.pdf)
14. [AI-инженерия: LLM API, RAG, агенты, MCP, Spring AI](docs/pdf/14-ai-engineering.pdf)
15. [Наблюдаемость и DevOps](docs/pdf/15-observability-devops.pdf)
16. [Безопасность и Spring Security](docs/pdf/16-security.pdf)
17. [WebFlux, gRPC, React + TS, Kotlin](docs/pdf/17-extras.pdf)
18. [Память в AI-системах](docs/pdf/18-ai-memory.pdf)
19. [Современные AI-инструменты вне Java](docs/pdf/19-ai-tools.pdf)
20. [Теория по базам данных](docs/pdf/20-db-theory.pdf)
21. [Алгоритмы и live coding](docs/src/21-algorithms-livecoding.md)
