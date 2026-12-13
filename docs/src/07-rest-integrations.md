# Блок 7. REST, интеграции, идемпотентность, webhooks, ретраи и отказоустойчивость

> **Цель блока:** проектировать HTTP API правильно (семантика методов, коды, ошибки, версии, пагинация), а интеграции с внешними системами — устойчиво: таймауты, ретраи с backoff, circuit breaker, idempotency keys, приём и отправка webhooks.
>
> **Нужно для вакансий Novera:** Java Backend Developer (REST), AI Product Engineer (REST API design, внешние API и webhooks с отказоустойчивостью — прямо в требованиях), Java / AI Engineer (вызовы LLM-провайдеров — те же ретраи/таймауты/429), Java + React Developer.
>
> **Время:** 75–90 минут. **Приоритет:** P1.
>
> **Слабое место из мок-интервью:** идемпотентность и check-then-act — задачи 7, 8, 19, 21.
>
> **Привычка ответа:** *что произойдёт → почему → варианты → компромиссы.*

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

## Уровень 1 — база

### 1. [Тест] Семантика HTTP-методов
Заполните: safe (не меняет состояние) / idempotent (повтор N раз = эффект как от одного) для `GET`, `HEAD`, `POST`, `PUT`, `PATCH`, `DELETE`. Ловушка: «`DELETE` второй раз вернул 404 — значит, он не идемпотентен?»

### 2. [Тест] Коды ответа
Сопоставьте ситуацию и код: (1) билет создан; (2) запрос принят, обработка асинхронная; (3) удалено, тело не нужно; (4) JSON не парсится; (5) нет/просрочен токен; (6) токен валиден, но нет прав; (7) место уже занято другим заказом; (8) `If-Match` не совпал с текущей версией; (9) поля валидны синтаксически, но нарушают бизнес-правило; (10) превышен лимит запросов; (11) upstream вернул мусор; (12) сервис перегружен / на обслуживании; (13) upstream не ответил вовремя.
Коды: 200, 201, 202, 204, 400, 401, 403, 404, 409, 412, 422, 429, 500, 502, 503, 504.

### 3. [Открытый] PUT vs PATCH
Чем отличаются? Почему PUT идемпотентен, а PATCH не обязательно? JSON Merge Patch (RFC 7396) vs JSON Patch (RFC 6902) — как в каждом «обнулить» поле?

### 4. [Баг] Контроллер
```java
@RestController
@RequestMapping("/tickets")
class TicketController {
    @PostMapping("/create")
    public Map<String, Object> create(@RequestBody TicketRequest req) {
        try {
            Ticket t = service.create(req);
            return Map.of("status", "ok", "ticket", t);
        } catch (Exception e) {
            return Map.of("status", "error", "message", e.toString(),
                          "trace", Arrays.toString(e.getStackTrace()));
        }
    }
}
```
Найдите минимум 6 проблем дизайна и безопасности. Перепишите.

### 5. [Открытый] Версионирование и совместимость
Способы версионирования API (URI, заголовок, media type). Какие изменения обратно совместимы, а какие ломают клиентов? Что такое tolerant reader? Как выводить из эксплуатации старую версию?

### 6. [Открытый] Пагинация в API
Offset/limit vs cursor. Как выглядит ответ с курсором? Почему `totalCount` бывает дорогим и что с этим делать?

## Уровень 2 — middle

### 7. [Дизайн] Idempotency-Key для POST /payments (слабое место)
Клиент (мобильное приложение) отправляет `POST /payments`, соединение рвётся, клиент повторяет запрос. Спроектируйте поддержку заголовка `Idempotency-Key`: таблица, состояния, что вернуть при повторе с тем же ключом (а) после успеха, (б) пока первый запрос ещё выполняется, (в) с тем же ключом, но другим телом. Как сделать проверку атомарной?

### 8. [Баг] Идемпотентность через Redis
```java
public PaymentResponse pay(String idemKey, PaymentRequest req) {
    String cached = redis.opsForValue().get("idem:" + idemKey);
    if (cached != null) return json.read(cached, PaymentResponse.class);
    PaymentResponse resp = provider.charge(req);
    redis.opsForValue().set("idem:" + idemKey, json.write(resp), Duration.ofHours(24));
    return resp;
}
```
Почему два одновременных повтора всё равно спишут деньги дважды? Как исправить? Что будет, если процесс упадёт между `charge` и `set`?

### 9. [Открытый] Ретраи
Какие ошибки ретраить, а какие нет? Почему нужен экспоненциальный backoff **с jitter**? Что такое retry storm и retry budget? Почему ретраи на каждом уровне цепочки сервисов опасны (посчитайте: 3 уровня × 3 попытки)?

### 10. [Баг] Таймауты
```java
@Bean
RestTemplate restTemplate() { return new RestTemplate(); }

public FareDto fare(String route) {
    return restTemplate.getForObject("http://fares/api/fares/{r}", FareDto.class, route);
}
```
Сервис тарифов «завис» (принимает соединения, но не отвечает). Что произойдёт с вашим сервисом через минуту под нагрузкой 200 RPS? Какие таймауты бывают и как их выбрать? Что такое deadline propagation?

### 11. [Открытый] Circuit breaker
Опишите состояния CLOSED / OPEN / HALF_OPEN и переходы. Какие параметры Resilience4j вы настроите (sliding window, failure rate, slow calls, wait duration, half-open calls)? Что делать в fallback? В каком порядке Resilience4j применяет Retry, CircuitBreaker, RateLimiter, TimeLimiter, Bulkhead и почему именно так?

### 12. [Тест] Паттерны устойчивости
Какой паттерн решает задачу?
1. Медленный сервис рекомендаций не должен занимать все потоки Tomcat.
2. Не превышать лимит провайдера SMS 20 запросов/с.
3. Перестать звать упавший сервис и дать ему восстановиться.
4. Временный сетевой сбой — повторить.
5. Вернуть кэшированные тарифы, если сервис тарифов недоступен.
Варианты: Retry, Circuit Breaker, Bulkhead, Rate Limiter, Fallback/graceful degradation.

### 13. [Баг] Приём webhook
```java
@PostMapping("/webhooks/payments")
public ResponseEntity<Void> onPayment(@RequestBody PaymentEvent event,
                                      @RequestHeader("X-Signature") String sig) throws Exception {
    String body = objectMapper.writeValueAsString(event);
    String expected = hmacSha256Hex(secret, body);
    if (!expected.equals(sig)) return ResponseEntity.status(401).build();
    orderService.markPaid(event.orderId());          // 2–5 секунд, вызывает ещё 2 сервиса
    return ResponseEntity.ok().build();
}
```
Найдите минимум 5 проблем. Как правильно принимать webhooks?

### 14. [Дизайн] Отправка webhooks клиентам
Ваш сервис должен уведомлять партнёров о смене статуса билета. Партнёров 300, у некоторых endpoint'ы часто недоступны. Спроектируйте доставку: гарантии, ретраи, подпись, порядок событий, изоляция «плохих» партнёров.

### 15. [Код] Обработка ошибок в Spring
Напишите `@RestControllerAdvice`, который возвращает ошибки в формате Problem Details: валидация → 400 со списком полей, `SeatTakenException` → 409, `ObjectOptimisticLockingFailureException` → 409, `EntityNotFoundException` → 404, остальное → 500 без внутренних деталей, с `traceId`.

### 16. [Открытый] ETag и условные запросы
Как с помощью `ETag`/`If-Match` реализовать оптимистическую блокировку на уровне HTTP (два менеджера редактируют один тариф)? Как `If-None-Match` экономит трафик?

### 17. [Дизайн] Долгие операции
Генерация отчёта занимает 2 минуты. Как спроектировать API? Сравните polling, webhook-колбэк, SSE/WebSocket.

## Уровень 3 — глубина

### 18. [Дизайн] Ненадёжный платёжный провайдер
Провайдер иногда отвечает через 40 с, иногда таймаутится, при этом платёж мог пройти. Есть API статуса платежа и webhooks (с опозданием до часа). Спроектируйте интеграцию так, чтобы не было ни двойных списаний, ни «зависших» заказов.

### 19. [Дожим] Ретрай POST по таймауту
«Клиент получил таймаут на `POST /payments` — ретраить?» → «А если сервер успел списать?» → «Кто генерирует Idempotency-Key — клиент или сервер? Когда?» → «Сколько хранить ключи?» → «Клиент повторил запрос через 25 часов?»

### 20. [Открытый] HTTP-клиенты и пулы соединений
Зачем пул соединений и keep-alive? Какие симптомы у исчерпания пула HTTP-клиента? Чем HTTP/2 отличается для межсервисного взаимодействия? Как выбрать размер пула?

### 21. [Тест] Идемпотентность — ловушки
Какие утверждения верны?
- A) Идемпотентность означает, что повторный запрос вернёт **тот же ответ**.
- B) `PUT /seats/7 {"status":"BOOKED","orderId":1}` идемпотентен по определению, но это не защищает от lost update при конкурентных PUT.
- C) `POST` можно сделать идемпотентным с помощью клиентского ключа идемпотентности.
- D) Если операция идемпотентна, её всегда безопасно ретраить параллельно.
- E) `UPDATE account SET balance = balance + 100` идемпотентен.

### 22. [Баг] @Retryable на неидемпотентной операции
```java
@Retryable(retryFor = Exception.class, maxAttempts = 5)
@Transactional
public void createOrderAndNotify(OrderRequest r) {
    Order o = orders.save(new Order(r));
    smsClient.send(r.phone(), "Заказ " + o.getId() + " создан");
    loyaltyClient.addPoints(r.userId(), 100);
}
```
Что произойдёт, если `loyaltyClient` упадёт с таймаутом? Найдите все проблемы.

### 23. [Дизайн] Массовый импорт
Партнёр хочет загрузить 100 000 билетов через API. Спроектируйте: синхронно или асинхронно, как передавать файл, как сообщать о частичных ошибках, как сделать повторную отправку безопасной.

### 24. [Открытый] Rate limiting на стороне сервера
Как сообщить клиенту о превышении лимита? Какие заголовки? Как клиент должен на это реагировать? Где реализовать лимит — в коде, в gateway? (Алгоритмы — в блоках 10 и 13.)

### 25. [Открытый] Contract-first
Code-first vs contract-first (OpenAPI). Какие плюсы у генерации клиентов/серверов из OpenAPI? Как ловить ломающие изменения в CI?

---

## Ответы и разбор {: .answers}

### 1. Семантика методов
| Метод | Safe | Idempotent |
|---|---|---|
| GET, HEAD (и OPTIONS) | да | да |
| PUT | нет | да |
| DELETE | нет | да |
| POST | нет | нет |
| PATCH | нет | не обязательно |

Идемпотентность — про **эффект на состояние сервера**, а не про одинаковый ответ: первый DELETE → 204, второй → 404, но состояние одно и то же («ресурса нет») → идемпотентен. Важность: клиенты, прокси и библиотеки могут автоматически повторять идемпотентные запросы при сетевых ошибках.

### 2. Коды ответа
1→201 (+ `Location`), 2→202, 3→204, 4→400, 5→401, 6→403, 7→409, 8→412, 9→422 (многие API используют 400 — главное, единообразие), 10→429 (+ `Retry-After`), 11→502, 12→503 (+ `Retry-After`), 13→504. 404 — когда ресурса нет (иногда и вместо 403, чтобы не раскрывать существование). 500 — непредвиденная ошибка сервера (баг). Ловушка: 401 — это «не аутентифицирован», несмотря на название Unauthorized.

### 3. PUT vs PATCH
PUT — **полная замена** представления ресурса (отсутствующие поля = удаляются/дефолт); повтор даёт то же состояние → идемпотентен. PATCH — частичное изменение по инструкции; `{"op":"add", "path":"/items/-", ...}` или «увеличить на 1» при повторе меняет состояние снова. Merge Patch (`application/merge-patch+json`): присланные поля заменяются, `null` → **удалить** поле; нельзя установить значение `null` и точечно менять массивы (заменяются целиком). JSON Patch (`application/json-patch+json`): список операций `add/remove/replace/move/copy/test`, обнулить — `{"op":"replace","path":"/discount","value":null}`; `test` позволяет условную операцию.

### 4. Контроллер
Проблемы:
1. Глагол в URI `/tickets/create` — ресурсный стиль: `POST /tickets`.
2. Всегда HTTP 200, даже при ошибке → клиенты, мониторинг, ретраи, кэши не видят ошибку.
3. Утечка внутренних деталей: `e.toString()` и стек-трейс (имена классов, SQL, версии библиотек) — OWASP «Security Misconfiguration»/information disclosure.
4. `catch (Exception)` смешивает ошибки клиента (валидация, 4xx) и сервера (5xx); нет логирования.
5. Нет валидации (`@Valid`), нет 201 + `Location`.
6. Возврат JPA-сущности `Ticket` наружу: lazy-поля, циклы, утечка внутренних полей, связка API со схемой БД; нужен DTO.
7. `Map<String,Object>` вместо типизированного контракта — нет схемы для OpenAPI.
```java
@PostMapping
public ResponseEntity<TicketResponse> create(@Valid @RequestBody CreateTicketRequest req,
                                             UriComponentsBuilder uri) {
    TicketResponse t = service.create(req);
    return ResponseEntity.created(uri.path("/tickets/{id}").build(t.id())).body(t);
}
```
Ошибки — через `@RestControllerAdvice` (задача 15).

### 5. Версионирование
URI (`/v1/...`) — просто и наглядно, хорошо кэшируется, но «версия всего API»; заголовок (`X-API-Version`) или media type (`application/vnd.novera.v2+json`) — чище с точки зрения REST, сложнее тестировать/кэшировать. Совместимые изменения: добавить необязательное поле в ответ, новый эндпоинт, необязательный параметр, новое значение enum (**только** если клиенты к этому готовы!). Ломающие: удалить/переименовать поле, сменить тип или семантику, сделать поле обязательным в запросе, изменить коды ответов/формат ошибок. Tolerant reader: клиент игнорирует неизвестные поля (`FAIL_ON_UNKNOWN_PROPERTIES=false` — в Spring Boot уже так) и не падает на неизвестных enum (`READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE`). Вывод из эксплуатации: заголовки `Deprecation`/`Sunset` (RFC 8594), метрики использования версии по клиентам, коммуникация и срок.

### 6. Пагинация
Offset: простой, можно прыгать на страницу N, но медленный на глубоких страницах и нестабильный при вставках. Cursor (keyset): стабильный и быстрый, только вперёд/назад.
```json
{ "items": [ ... ], "nextCursor": "eyJjcmVhdGVkQXQiOiIyMDI2LTEyLTAxVDEwOjAwOjAwWiIsImlkIjo0Mn0", "hasMore": true }
```
Курсор непрозрачный (base64 от последних значений ключа сортировки, можно подписать/зашифровать). `count(*)` по большой таблице с фильтрами = полный скан — заменить на «есть ли ещё» (`limit n+1`), приблизительные значения (`reltuples`) или отдельный кэшируемый счётчик.

### 7. Idempotency-Key
Таблица:
```sql
create table idempotency_key (
  key           text        not null,
  client_id     text        not null,
  request_hash  text        not null,            -- sha256 тела + метод + путь
  status        text        not null,            -- IN_PROGRESS | COMPLETED
  response_code int,
  response_body jsonb,
  created_at    timestamptz not null default now(),
  primary key (client_id, key)
);
```
Алгоритм:
1. Атомарно «застолбить»: `INSERT ... VALUES (..., 'IN_PROGRESS') ON CONFLICT DO NOTHING`. Вставилось → мы первые → выполняем операцию.
2. Не вставилось → читаем запись: (в) хэш тела отличается → **422** (`Idempotency-Key reused with different payload`); (а) `COMPLETED` → вернуть **сохранённый** код и тело (тот же `paymentId`, без повторного списания); (б) `IN_PROGRESS` → **409 Conflict** (или ждать с таймаутом) — клиент повторит позже.
3. После операции: `status = COMPLETED`, сохранить ответ. Лучше в одной транзакции с бизнес-записью (платёж в своей БД) — тогда нет окна «сделали, но не записали». Для внешнего вызова (провайдер) — передать ему **тот же** ключ, чтобы он тоже дедуплицировал.
4. Если процесс упал в `IN_PROGRESS` — запись «зависла»: TTL блокировки (`locked_until`) + восстановление через проверку статуса у провайдера, а не слепой повтор.
5. Хранение — 24 часа–несколько дней (как у Stripe — не менее 24 часов), затем чистка. Ключ — в скоупе клиента. Ошибки валидации (4xx) обычно тоже кэшируются; 5xx — по политике (часто запись удаляют, позволяя повтор).
Это стандартный подход (Stripe, IETF draft `Idempotency-Key` header).

### 8. Идемпотентность через Redis
Это check-then-act: два запроса одновременно делают `GET` → оба `null` → оба вызывают `charge`. Исправление — атомарный захват: `SET idem:{key} IN_PROGRESS NX EX 86400` (`setIfAbsent(key, "IN_PROGRESS", Duration)` в Spring Data Redis). Успех → выполняем и перезаписываем результатом; неуспех → читаем: результат → вернуть, `IN_PROGRESS` → 409. Падение между `charge` и записью результата: ключ остался `IN_PROGRESS` (до TTL) → повторы получают 409, а статус платежа неизвестен → нужен reconciliation (запрос статуса у провайдера по тому же idempotency key). Если бы не было `IN_PROGRESS`-маркера, повтор после падения списал бы повторно. Redis без AOF/репликации может потерять ключ при рестарте — для денег источник истины лучше в БД (задача 7), а Redis — как быстрый слой.

### 9. Ретраи
Ретраить: таймауты соединения, `502/503/504`, `429` (с учётом `Retry-After`), сетевые сбои, `40001`/deadlock в БД — и **только** если операция идемпотентна (или защищена ключом). Не ретраить: `400/401/403/404/409/422` (повтор даст то же самое), ошибки бизнес-логики, `500` — осторожно (часто баг).
Экспоненциальный backoff (100 мс, 200, 400, ...) даёт системе восстановиться; **jitter** (случайный разброс, «full jitter»: `random(0, base * 2^n)`) не даёт тысячам клиентов, упавших одновременно, ретраить синхронными волнами (thundering herd).
Retry storm: сервис перегружен → ответы медленные/ошибочные → все клиенты ретраят → нагрузка ×3 → сервис не может выйти из перегрузки. Retry budget: ретраи не более, например, 10–20% от успешных запросов (подход gRPC/Envoy/Finagle) + circuit breaker.
Умножение: A → B → C, каждый делает 3 попытки → C получит до **3 × 3 × 3 = 27** запросов на один пользовательский. Правило: ретраить на одном уровне (обычно ближе к краю/клиенту) или с бюджетом, передавать дедлайн.

### 10. Таймауты
`new RestTemplate()` использует `SimpleClientHttpRequestFactory` (`HttpURLConnection`) с **бесконечными** таймаутами по умолчанию. Зависший upstream → каждый поток Tomcat (200 по умолчанию) застревает на чтении → через ~1 с при 200 RPS все потоки заняты → ваш сервис перестаёт отвечать **на все** эндпоинты, включая health → каскадный отказ.
Таймауты: **connect** (установление TCP/TLS, обычно 0,5–2 с), **read/response** (ожидание данных/ответа — по p99 upstream с запасом), **общий дедлайн** запроса; плюс таймаут получения соединения из пула. Выбор: от SLA своего эндпоинта сверху вниз (бюджет), с учётом ретраев (таймаут × попытки < бюджета).
```java
@Bean
RestClient fareClient(RestClient.Builder b) {
    var settings = ClientHttpRequestFactorySettings.defaults()
            .withConnectTimeout(Duration.ofMillis(500))
            .withReadTimeout(Duration.ofSeconds(2));
    return b.baseUrl("http://fares")
            .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
            .build();
}
```
(API настройки фабрики зависит от версии Boot — суть: явные connect/read таймауты.) Плюс bulkhead/circuit breaker (задача 11).
Deadline propagation: передавать оставшееся время запроса вниз по цепочке (gRPC делает это нативно через `grpc-timeout`; в HTTP — свой заголовок), чтобы нижние сервисы не работали над запросом, который вызывающий уже бросил.

### 11. Circuit breaker
- **CLOSED** — вызовы идут, считается статистика в скользящем окне. Доля ошибок (или медленных вызовов) ≥ порога при минимуме вызовов → **OPEN**.
- **OPEN** — вызовы сразу отклоняются (`CallNotPermittedException`) → быстрый fallback, upstream отдыхает. Через `waitDurationInOpenState` → **HALF_OPEN**.
- **HALF_OPEN** — пропускается ограниченное число пробных вызовов; успешны → CLOSED, нет → снова OPEN.
Параметры Resilience4j: `slidingWindowType` (COUNT_BASED/TIME_BASED) и `slidingWindowSize`, `minimumNumberOfCalls` (чтобы не открыться от 1 ошибки из 2), `failureRateThreshold` (по умолчанию 50%), `slowCallDurationThreshold` + `slowCallRateThreshold` (медленные ответы — тоже отказ!), `waitDurationInOpenState` (по умолчанию 60 с), `permittedNumberOfCallsInHalfOpenState`, `recordExceptions`/`ignoreExceptions` (4xx бизнес-ошибки не должны открывать breaker).
Fallback: кэшированные/устаревшие данные, значение по умолчанию, деградация функции (без рекомендаций), постановка в очередь «сделаем позже», понятная ошибка 503. Fallback не должен сам звать тот же сервис.
Порядок аннотаций Resilience4j по умолчанию: `Retry ( CircuitBreaker ( RateLimiter ( TimeLimiter ( Bulkhead ( function ) ) ) ) )` — Retry снаружи: каждая попытка проходит через breaker и учитывается в статистике; когда breaker открыт, ретраи сразу получают отказ (настройте Retry не ретраить `CallNotPermittedException`), TimeLimiter ограничивает каждую попытку, Bulkhead — ближе всего к вызову.

### 12. Паттерны
1 — Bulkhead (отдельный ограниченный пул/семафор на зависимость); 2 — Rate Limiter (клиентский); 3 — Circuit Breaker; 4 — Retry (с backoff, для идемпотентных); 5 — Fallback (graceful degradation). На практике комбинируются.

### 13. Приём webhook
Проблемы:
1. **Подпись по пересериализованному телу**: после парсинга и `writeValueAsString` порядок полей, пробелы, формат чисел отличаются → подпись не сойдётся (или сойдётся «случайно»). Подписывается **сырое тело** — читать `@RequestBody byte[]`/`String`, проверять, потом парсить.
2. `String.equals` — сравнение не за постоянное время → timing attack. Нужно `MessageDigest.isEqual(a, b)`.
3. Нет защиты от **replay**: перехваченный валидный запрос можно повторить. Нужна метка времени в подписи (`t=...`) и окно допуска (Stripe — 5 минут по умолчанию) + дедупликация по `event.id`.
4. Тяжёлая синхронная обработка 2–5 с → провайдер получит таймаут и **повторит** доставку → дубли; при сбое — ошибка без повтора с нашей стороны. Правильно: проверить подпись, **сохранить** событие (inbox-таблица с UNIQUE по `event_id`) и быстро ответить 2xx; обработка асинхронно.
5. Нет **идемпотентности**: повторная доставка (провайдеры гарантируют at-least-once) повторно пометит заказ оплаченным и, например, повторно начислит бонусы.
6. **Порядок не гарантирован**: `payment.refunded` может прийти раньше `payment.succeeded` → обработка как state machine (переходы только вперёд, сравнение по версии/времени события), либо не доверять payload и **перезапрашивать актуальный статус** через API провайдера.
7. Секрет — из secret manager, поддержка двух секретов при ротации; отдельный endpoint вне общей аутентификации, но с allowlist IP, если провайдер публикует диапазоны.
```java
@PostMapping("/webhooks/payments")
public ResponseEntity<Void> onPayment(@RequestBody byte[] raw,
                                      @RequestHeader("X-Signature") String header) {
    SignatureHeader h = SignatureHeader.parse(header);               // t=..., v1=...
    if (Math.abs(Instant.now().getEpochSecond() - h.timestamp()) > 300) return ResponseEntity.status(400).build();
    byte[] expected = hmacSha256(secret, concat((h.timestamp() + ".").getBytes(UTF_8), raw)); // HMAC(t + "." + rawBody)
    if (!MessageDigest.isEqual(expected, h.signature())) return ResponseEntity.status(401).build();
    PaymentEvent e = objectMapper.readValue(raw, PaymentEvent.class);
    inbox.saveIfAbsent(e.id(), raw);                                 // ON CONFLICT DO NOTHING
    return ResponseEntity.ok().build();                              // обработка — асинхронно из inbox
}
```

### 14. Отправка webhooks
- Гарантия **at-least-once**: событие пишется в outbox в транзакции смены статуса; диспетчер доставляет; получатели обязаны дедуплицировать по `event_id` (документируем).
- Ретраи с экспоненциальным backoff + jitter, растянутые на часы/сутки (например, 1 мин, 5, 30, 2 ч, ... до 24–72 ч); 2xx = доставлено, 410 = отписка, 4xx/5xx/таймаут = повтор. Таймаут запроса короткий (5–10 с).
- Подпись HMAC-SHA256 по `timestamp.rawBody` с секретом на партнёра, ротация с периодом двух секретов; `event_id`, `type`, `created_at`, версия схемы в payload.
- Порядок: глобальный не гарантируем; можно гарантировать порядок по ресурсу (очередь на партнёра+ресурс, следующее событие ждёт подтверждения предыдущего) — ценой задержек; проще — версия/`sequence` в событии + «тонкие» события (только id и тип, партнёр запрашивает актуальное состояние).
- Изоляция: очередь/воркеры **на партнёра** (или партиционирование по partnerId), лимит параллельности на партнёра, circuit breaker на endpoint, автоматическое отключение endpoint'а после N дней неудач с уведомлением, dashboard доставок и ручной redelivery. Так один медленный партнёр не задерживает остальных 299.
- Безопасность: защита от SSRF (запрет приватных адресов в URL партнёра, разрешение DNS и проверка IP).

### 15. @RestControllerAdvice
```java
@RestControllerAdvice
class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
        pd.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(f -> Map.of("field", f.getField(), "message", String.valueOf(f.getDefaultMessage())))
                .toList());
        return pd;
    }

    @ExceptionHandler({SeatTakenException.class, ObjectOptimisticLockingFailureException.class})
    ProblemDetail conflict(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Resource state conflict, retry or choose another seat");
    }

    @ExceptionHandler(EntityNotFoundException.class)
    ProblemDetail notFound(EntityNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Unexpected error", ex);                       // traceId попадёт в лог через MDC
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error");
        pd.setProperty("traceId", MDC.get("traceId"));
        return pd;
    }
}
```
Формат — RFC 9457 (заменил RFC 7807): `type`, `title`, `status`, `detail`, `instance` + расширения; content type `application/problem+json`. Spring 6 поддерживает `ProblemDetail` нативно (`spring.mvc.problemdetails.enabled=true` для стандартных исключений MVC). Для оптимистической блокировки сообщение не раскрывает внутренности, но даёт клиенту понять, что нужен повтор.

### 16. ETag
`GET /tariffs/5` → `ETag: "v7"` (версия сущности/хэш). Менеджер редактирует и шлёт `PUT /tariffs/5` с `If-Match: "v7"`. Сервер: `UPDATE ... WHERE id = 5 AND version = 7`; 0 строк → **412 Precondition Failed** (кто-то успел изменить) → клиент перечитывает и решает. Это `@Version` (блок 5), вынесенный в HTTP — защита от lost update между пользователями, у которых данные «висят» в браузере минутами. Можно требовать `If-Match` для изменений (иначе 428 Precondition Required). `If-None-Match: "v7"` на GET → **304 Not Modified** без тела, если не изменилось (Spring: `ShallowEtagHeaderFilter` экономит трафик, но не работу сервера; «глубокий» ETag из версии экономит и запрос к данным).

### 17. Долгие операции
`POST /reports` → **202 Accepted** + `Location: /reports/jobs/123` (+ `Retry-After`); `GET /reports/jobs/123` → `{status: PENDING|RUNNING|DONE|FAILED, progress, resultUrl}`; результат — ссылка (часто presigned URL в S3, блок 11). Сам `POST` идемпотентен по ключу.
- Polling: просто, работает через любые прокси/файрволы; лишние запросы и задержка до интервала опроса.
- Webhook: нет опроса, но нужен публичный endpoint у клиента, подпись, ретраи (задача 14) — для server-to-server.
- SSE/WebSocket: мгновенные обновления прогресса в UI; держат соединения (балансировщики, таймауты простоя, масштабирование), SSE — однонаправленный и проще (HTTP), WebSocket — двунаправленный. Для LLM-стриминга ответов обычно SSE.

### 18. Ненадёжный провайдер
- Состояния платежа: `CREATED → PENDING → SUCCEEDED | FAILED | UNKNOWN`. Создание записи платежа с нашим `paymentId` **до** вызова (outbox/транзакция), вызов провайдера вне транзакции с `Idempotency-Key = paymentId` (провайдер дедуплицирует повтор).
- Таймаут ≠ отказ: результат «неизвестен» → статус `UNKNOWN`, **не** повторять слепо без ключа идемпотентности; повтор с тем же ключом безопасен.
- Три независимых источника истины сходятся: синхронный ответ, webhook (идемпотентный приём, задача 13), **reconciliation-джоба**: для `PENDING/UNKNOWN` старше N минут запрашивает статус по API с backoff; плюс ежедневная сверка реестра провайдера с нашими записями.
- Переходы статуса — только допустимые (state machine, условный UPDATE `WHERE status IN (...)`) → поздний/повторный webhook не откатит `SUCCEEDED` в `PENDING`.
- Заказ: держится в `AWAITING_PAYMENT` с TTL брони мест; по истечении без подтверждения — отмена и, если платёж всё же пришёл позже, автоматический возврат (компенсация).
- Пользователю — честный статус «платёж обрабатывается», а не ошибка.
- Таймауты клиента согласованы: read-timeout 10–15 с, остальное «добирает» reconciliation; circuit breaker, чтобы при деградации провайдера не держать потоки.

### 19. Ретрай POST по таймауту
- Таймаут — неизвестный исход: запрос мог не дойти, мог выполниться, мог выполниться без доставки ответа. Слепой ретрай POST → риск двойного списания.
- Решение — ключ идемпотентности; тогда ретрай безопасен, сервер вернёт сохранённый результат.
- Генерирует **клиент**, один раз на «намерение пользователя» (нажатие «Оплатить»), до первой попытки, и переиспользует при всех повторах (сохраняя локально). Сервер не может сгенерировать ключ — он не отличит повтор от нового запроса.
- Хранить — дольше максимального окна ретраев клиента (обычно ≥ 24 ч).
- Через 25 часов ключ уже удалён → запрос будет обработан как новый. Защита второго уровня — бизнес-уникальность: один успешный платёж на заказ (`UNIQUE(order_id) WHERE status = 'SUCCEEDED'`), проверка статуса заказа. Идемпотентность нужна на уровне домена, а не только транспорта.

### 20. HTTP-клиенты и пулы
TCP + TLS handshake стоят 1–3 RTT и CPU; keep-alive и пул переиспользуют соединения. Исчерпание пула: запросы ждут свободное соединение (`ConnectionPoolTimeoutException`/`PoolAcquireTimeoutException`), латентность растёт при нормальном upstream, потоки висят — смотреть метрики пула (leased/pending). Типичная причина — не закрытый `Response`/stream (соединение не возвращается) или слишком маленький лимит «на хост» (Apache HttpClient 5 по умолчанию — 5 соединений на маршрут!). HTTP/2: мультиплексирование многих запросов в одном соединении (нет head-of-line blocking на уровне HTTP, но есть на TCP), сжатие заголовков, основа gRPC; но одно соединение «прилипает» к одному поду за L4-балансировщиком — нужен L7/клиентская балансировка. Размер пула ≈ целевой RPS × латентность (закон Литтла: 200 RPS × 0,1 с = 20 одновременных) с запасом, но с верхней границей, защищающей upstream.

### 21. Идемпотентность — ловушки
Верно: **B, C**.
- A — неверно: про эффект, не про ответ.
- B — верно: два конкурентных PUT с разными `orderId` — последний победит (lost update); нужна условность (`If-Match`/версия, задача 16).
- D — неверно: параллельные идемпотентные запросы всё равно могут гоняться (и создают лишнюю нагрузку); для POST с ключом — второй получит 409.
- E — неверно: каждый повтор добавляет 100. Идемпотентный вариант: `INSERT INTO ledger(operation_id, ...) ON CONFLICT DO NOTHING` + пересчёт или условный UPDATE с id операции.

### 22. @Retryable на неидемпотентной операции
Порядок прокси: если Retry снаружи транзакции — каждая попытка откатывает заказ, но **SMS уже отправлено** (внешний побочный эффект не откатывается) → клиент получит до 5 SMS о заказах с разными (откатившимися!) id; `loyaltyClient` по таймауту мог **начислить** баллы → до 5 начислений. Если Retry внутри транзакции (порядок наоборот) — повтор в той же, возможно rollback-only, транзакции. Ещё: `retryFor = Exception.class` ретраит и ошибки валидации/бизнес-ошибки; нет backoff; внешние вызовы держат транзакцию и соединение (блок 5, задача 21).
Правильно: транзакция только для `orders.save` + запись событий `OrderCreated` в outbox; SMS и лояльность — отдельные идемпотентные консьюмеры (ключ `orderId`), со своими ретраями; ретраить только транзиентные ошибки с backoff.

### 23. Массовый импорт
- Асинхронно: `POST /imports` → получаем `importId` и **presigned URL** для загрузки файла (CSV/NDJSON) напрямую в S3 (не гоним 100 МБ через сервис, блок 11) → по событию загрузки (S3 event/Kafka) начинается обработка → `GET /imports/{id}` со статусом и прогрессом, по окончании — отчёт об ошибках (файл с номерами строк и причинами).
- Частичные ошибки: построчная валидация, валидные строки импортируются, невалидные — в отчёт (или режим all-or-nothing по флагу — дороже, staging-таблица и одна финальная транзакция).
- Повторная отправка: idempotency key на импорт (`POST /imports` с `Idempotency-Key`/хэшем файла) + идемпотентная вставка строк по бизнес-ключу (`external_id` UNIQUE, `ON CONFLICT DO UPDATE/NOTHING`) → повтор того же файла не создаёт дублей.
- Обработка чанками (по 1 000) с сохранением прогресса — рестарт продолжается с места падения; `COPY` в staging + `INSERT ... SELECT ... ON CONFLICT` для скорости.
- Лимиты на размер файла, rate limit на партнёра, уведомление о завершении (webhook).

### 24. Rate limiting
Ответ **429 Too Many Requests** + `Retry-After` (секунды или дата). Информационные заголовки: де-факто `X-RateLimit-Limit/Remaining/Reset`, стандартизуемые IETF `RateLimit-Policy`/`RateLimit` (draft httpapi-ratelimit-headers). Клиент: уважать `Retry-After`, backoff с jitter, клиентский rate limiter, не ретраить мгновенно. Где: грубая защита (по IP, по ключу API) — на gateway/ingress (Nginx, Envoy, Spring Cloud Gateway с Redis), бизнес-лимиты (тарифный план, «5 попыток оплаты в минуту на пользователя») — в сервисе; в кластере — общий счётчик (Redis, блок 10).

### 25. Contract-first
Code-first (springdoc генерирует OpenAPI из кода) — быстро, но контракт — побочный продукт, легко сломать случайно. Contract-first: OpenAPI-спека — источник истины, ревьюится до кода; `openapi-generator` генерирует интерфейсы контроллеров и клиентов (Java, TypeScript для React-фронтенда) → фронт и бэк работают параллельно, mock-сервер из спеки. CI: линтинг (Spectral), проверка ломающих изменений диффом спек (`oasdiff breaking`, openapi-diff) против main, контрактные тесты (Spring Cloud Contract, Pact — блок 12), валидация ответов на соответствие схеме в интеграционных тестах.
