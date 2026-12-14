# Прогресс

Отмечайте упражнение, когда тесты модуля по нему зелёные локально.

## algorithms

- [ ] `01-rle` — RLE
- [ ] `02-compress-ranges` — Сжатие в диапазоны
- [ ] `03-merge-intervals` — Слияние интервалов
- [ ] `04-two-sum` — Two Sum
- [ ] `05-valid-brackets` — Скобки
- [ ] `06-anagram-groups` — Группы анаграмм
- [ ] `07-reverse-list` — Разворот списка
- [ ] `08-mirror-tree` — Зеркало дерева
- [ ] `09-flood-fill` — Заливка
- [ ] `10-knight` — Кратчайший путь коня
- [ ] `11-backspace` — Строки с Backspace
- [ ] `12-longest-substring` — Подстрока без повторов
- [ ] `13-palindrome` — Палиндром
- [ ] `14-sliding-average` — Скользящее среднее
- [ ] `15-bot-detector` — Детектор ботов
- [ ] `16-topo-sort` — Топологическая сортировка
- [ ] `17-quickselect` — QuickSelect
- [ ] `18-lower-bound` — Нижняя граница
- [ ] `19-subarray-sum` — Подмассив с заданной суммой
- [ ] `20-unique-duplicates` — Уникальные и дубликаты
- [ ] `21-longest-ones` — Единицы и не больше k нулей
- [ ] `22-lru` — Потокобезопасный LRU
- [ ] `23-ring-buffer` — Кольцевой буфер
- [ ] `24-bounded-queue` — Ограниченная блокирующая очередь
## code-review

- [ ] `01-transfer-review` — Ревью сервиса перевода
- [ ] `02-daily-limit` — Суточный лимит
## sql-practice

- [ ] `01-clients-at-most-five` — Клиенты с не больше чем 5 счетами
- [ ] `02-second-salary` — Вторая зарплата
- [ ] `03-running-balance` — Нарастающий остаток
- [ ] `04-top-n` — Топ-2 в отделе
- [ ] `05-free-seats` — Сеансы со свободными местами
- [ ] `06-duplicate-emails` — Дубликаты почты
- [ ] `07-gaps-and-islands` — Острова дней
- [ ] `08-anti-join` — Покупатели без заказов
## java-core

- [ ] `01-equals-hashcode` — equals, hashCode и изменяемый ключ
- [ ] `02-generics-pecs` — PECS: copy и Stack
- [ ] `03-immutability` — Защитное копирование
- [ ] `04-streams-collectors` — Коллекторы, порядок, параллель
- [ ] `05-records-sealed` — sealed и pattern matching
## concurrency

- [ ] `01-arraylist-race` — Потерянные обновления из пула потоков
- [ ] `02-completable-future` — Fan-out, ошибка на элемент, таймаут
- [ ] `03-loading-cache` — Один loader на ключ
- [ ] `04-deadlock` — Перевод между счетами
- [ ] `05-blocking-queue` — Блокирующий конвейер
- [ ] `06-virtual-threads` — Виртуальные потоки
## spring-transactions-jpa

- [ ] `01-self-invocation` — Self-invocation и откат
- [ ] `02-rollback-for` — Checked exception
- [ ] `03-requires-new` — REQUIRES_NEW
- [ ] `04-n-plus-one` — Счётчик запросов
- [ ] `05-lazy-initialization` — DTO внутри сессии
- [ ] `06-optimistic-retry` — @Version и повтор
## postgres-concurrency

- [ ] `01-lost-update` — Три фикса брони места
- [ ] `02-skip-locked` — Очередь задач
- [ ] `03-window-functions` — RANK и нарастающая сумма
- [ ] `04-recursive-cte` — Дерево категорий
- [ ] `05-index-explain` — Индекс и план
## rest-integrations

- [ ] `01-idempotency` — Idempotency-Key
- [ ] `02-resilience4j` — Таймаут, ретраи, breaker
- [ ] `03-hmac-webhook` — Подпись вебхука
- [ ] `04-problem-detail` — RFC 7807
## kafka

- [ ] `01-idempotent-consumer` — Двойная доставка
- [ ] `02-transactional-outbox` — Крах между send и mark
- [ ] `03-retry-dlt` — Повтор и dead letter
- [ ] `04-key-ordering` — Порядок по ключу
## redis-cache

- [ ] `01-cache-aside` — Инвалидация
- [ ] `02-stampede` — Толпа на промах
- [ ] `03-distributed-lock` — TTL и fencing
- [ ] `04-rate-limiter` — Скользящее окно
## object-storage-s3

- [ ] `01-multipart` — Большой объект
- [ ] `02-presigned` — Подписанный URL
- [ ] `03-content-hash` — Идемпотентная загрузка
- [ ] `04-orphan-cleanup` — Сироты в бакете
## microservices-patterns

- [ ] `01-orchestrated-saga` — Оркестратор и компенсации
- [ ] `02-choreography` — События вместо координатора
- [ ] `03-inbox-outbox` — Транзакционные входящие и исходящие
- [ ] `04-contract` — Pact-стиль
- [ ] `05-trace-propagation` — traceparent между потоками
- [ ] `06-circuit-breaker` — Состояния breaker
## ai-rag

- [ ] `01-chunking` — Нарезка текста
- [ ] `02-cosine` — Косинус и порядок
- [ ] `03-pgvector` — Поиск в Postgres
- [ ] `04-hybrid-rrf` — Reciprocal rank fusion
- [ ] `05-structured-output` — JSON модели и один ремонт
- [ ] `06-injection-and-eval` — Инъекции и recall@k
## ai-agent-memory

- [ ] `01-conversation-buffer` — Окно и бюджет токенов
- [ ] `02-summary-compression` — Сжатие фейковой моделью
- [ ] `03-semantic-memory` — Факты: ключ, дедуп, забывание
- [ ] `04-episodic-memory` — Эпизоды
- [ ] `05-context-assembly` — Сборка контекста
- [ ] `06-pii-redaction` — PII до записи
## ai-agent-tools

- [ ] `01-tool-loop` — Цикл и предел шагов
- [ ] `02-tool-retries` — Ретраи и ошибки аргументов
- [ ] `03-idempotent-side-effect` — Повторный charge
- [ ] `04-mcp-registry` — Реестр и JSON Schema
## security

- [ ] `01-jwt-validation` — Подпись, срок, аудитория
- [ ] `02-refresh-rotation` — Ротация и отзыв семьи
- [ ] `03-jwks` — Resource server и тестовый JWKS
- [ ] `04-abac` — AuthorizationManager
- [ ] `05-cors-csrf` — CORS и CSRF
- [ ] `06-client-credentials` — Токен сервиса, не пользователя
## system-design-katas

- [ ] `01-token-bucket` — Token bucket
- [ ] `02-ticket-office` — Билеты без двойной продажи
- [ ] `03-idempotency-store` — Кэш идемпотентности
