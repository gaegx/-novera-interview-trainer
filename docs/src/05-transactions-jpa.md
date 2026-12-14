# Блок 5. Транзакции, JPA и Hibernate

> **Цель блока:** понимать механизм `@Transactional` до уровня прокси и `ThreadLocal`, правила отката, propagation, persistence context и dirty checking, N+1, и — главное — уметь правильно назвать и устранить гонки при конкурентном изменении данных.
>
> **Нужно для вакансий Novera:** Java Backend Developer (Hibernate/Spring Data JPA прямо в требованиях), Java / AI Engineer, Java + React Developer.
>
> **Время:** 90 минут. **Приоритет:** P1 — самый важный блок по итогам мок-интервью.
>
> **Слабые места из мок-интервью:**
> (b) self-invocation `@Transactional` и checked-исключения без отката — задачи 2, 3, 4, 8;
> (c) правильное название аномалии (lost update vs non-repeatable read) и способы исправления — задачи 15–18, 23;
> (a) идемпотентный консьюмер и check-then-act — задачи 9, 22.
>
> **Привычка ответа:** *что произойдёт → почему → варианты → компромиссы.*

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

Во всех задачах: Spring Boot 3, Hibernate 6, PostgreSQL (уровень изоляции по умолчанию — READ COMMITTED), `spring.jpa.open-in-view=false`, если не сказано иное.

## Теория коротко

Сначала прочитайте этот раздел, потом решайте задачи. Здесь собраны темы блока простыми словами.

### 1. Что делает @Transactional

**Простыми словами.** `@Transactional` — не магия внутри метода. Spring оборачивает бин в **прокси**. Когда метод вызывают снаружи, вызов попадает в прокси: он открывает транзакцию, вызывает ваш метод, а потом делает commit или rollback.

Как это работает:

1. Прокси перехватывает вызов.
2. Менеджер транзакций получает соединение и делает `BEGIN`.
3. Соединение и транзакция кладутся в `ThreadLocal`, поэтому все вызовы в этом же потоке видят одну транзакцию.
4. Метод завершился без «откатывающего» исключения → `COMMIT`. Иначе → `ROLLBACK`.
5. Ресурсы освобождаются, `ThreadLocal` очищается.

```java
@Transactional
public void pay(Long id) { /* все запросы к БД здесь — в одной транзакции */ }
```

**Self-invocation.** Если метод вызывает `this.other()`, прокси не участвует, и `@Transactional` у `other` не работает. Также аннотация не действует на `private`-методы при прокси.

**Типичная ошибка.** Вызывать транзакционный метод из другого метода того же класса и ждать новую транзакцию.

### 2. Правила отката

**Простыми словами.** По умолчанию Spring откатывает транзакцию при **unchecked**-исключениях (`RuntimeException` и `Error`). При **checked**-исключениях (`Exception`, но не `RuntimeException`) транзакция по умолчанию **коммитится**.

```java
@Transactional(rollbackFor = Exception.class)
public void save() throws IOException { ... }
```

Если исключение поймано внутри метода и не проброшено дальше, прокси его не увидит и сделает commit.

**Типичная ошибка.** Бросать checked-исключение и думать, что будет откат.

### 3. Propagation

**Простыми словами.** Propagation отвечает на вопрос: что делать, если транзакция уже есть.

- `REQUIRED` (по умолчанию) — присоединиться к существующей или создать новую;
- `REQUIRES_NEW` — приостановить текущую и открыть новую, независимую;
- `NESTED` — savepoint внутри текущей транзакции;
- `SUPPORTS` — выполнить в транзакции, если она есть;
- `NOT_SUPPORTED`, `NEVER`, `MANDATORY` — без транзакции / запрет / требование транзакции.

**UnexpectedRollbackException.** Если внутренний метод с `REQUIRED` упал и пометил общую транзакцию rollback-only, внешний метод может поймать исключение, но при коммите получит `UnexpectedRollbackException`.

**Типичная ошибка.** Ожидать, что `REQUIRES_NEW` сработает при вызове через `this`.

### 4. Persistence context и dirty checking

**Простыми словами.** Persistence context (контекст персистентности) — «память» Hibernate на время транзакции. Загруженные сущности там **managed**. В конце транзакции Hibernate сравнивает их с исходным снимком и сам генерирует `UPDATE` для изменённых. Это **dirty checking**, поэтому `save()` для изменённой managed-сущности не нужен.

```java
@Transactional
public void rename(Long id) {
    User u = repo.findById(id).orElseThrow();
    u.setName("New"); // UPDATE выполнится при flush, без save()
}
```

В пределах одного persistence context повторный `findById` с тем же id вернёт **тот же объект** (кэш первого уровня).

Состояния сущности: transient (новая) → persistent (managed) → detached (вне контекста) → removed.

**`save()` с заданным id.** Если id задан вручную, Spring Data может решить, что сущность уже существует, и вызвать `merge()` (SELECT + INSERT/UPDATE) вместо `persist()`.

**Типичная ошибка.** Вызывать `save()` после каждого изменения managed-сущности и думать, что без него изменения не сохранятся.

### 5. Загрузка связей: LAZY, EAGER, N+1

**FetchType по умолчанию:** `@ManyToOne` и `@OneToOne` — `EAGER`; `@OneToMany` и `@ManyToMany` — `LAZY`.

**N+1** — один запрос за список из N сущностей и ещё N запросов за связи каждой.

```java
List<Order> orders = repo.findAll();          // 1 запрос
orders.forEach(o -> o.getItems().size());    // + N запросов
```

Решения: `JOIN FETCH`, `@EntityGraph`, `@BatchSize` / `hibernate.default_batch_fetch_size`, DTO-проекции.

**JOIN FETCH и пагинация.** Если fetch join тянет коллекцию, Hibernate не может применить LIMIT на уровне БД корректно и может пагинировать в памяти (с предупреждением). Лучше: сначала выбрать id страницы, потом загрузить связи.

**LazyInitializationException.** Ленивая связь загружается только пока открыт persistence context. Если обратиться к ней после закрытия транзакции — исключение. Open Session in View держит сессию открытой на весь HTTP-запрос и прячет проблему, но создаёт запросы к БД во view; в этих блоках `spring.jpa.open-in-view=false`.

**Типичная ошибка.** Лечить `LazyInitializationException` включением EAGER везде.

### 6. Уровни изоляции и аномалии

**Простыми словами.** Изоляция определяет, что одна транзакция видит из работы другой. PostgreSQL по умолчанию — **READ COMMITTED**.

Аномалии:

- **Dirty read** — прочитать незакоммиченные изменения (в PostgreSQL не бывает).
- **Non-repeatable read** — два чтения одной строки в одной транзакции дают разные значения, потому что между ними другая транзакция её изменила и закоммитила.
- **Phantom read** — повторный запрос по условию возвращает другой набор строк.
- **Lost update** — две транзакции читают значение, обе вычисляют новое и записывают; изменение одной теряется.
- **Write skew** — две транзакции читают пересекающиеся данные и меняют разные строки, вместе нарушая правило.

```text
T1: читает места = 1
T2: читает места = 1
T1: пишет места = 0, commit
T2: пишет места = 0, commit   -- lost update: продали дважды одно место? счётчик неверен
```

Важно: lost update — это про **потерю записи**, а non-repeatable read — про **разные результаты чтения**. В READ COMMITTED lost update возможен, если читать, менять в памяти и писать обратно.

В PostgreSQL READ COMMITTED при `UPDATE` ждёт конкурента и затем перечитывает новую версию строки, поэтому `UPDATE ... SET x = x - 1` сам по себе lost update не теряет. Проблема возникает, когда решение принимается в Java по ранее прочитанному значению.

Уровень задаётся `@Transactional(isolation = Isolation.SERIALIZABLE)`.

**Типичная ошибка.** Называть lost update «non-repeatable read».

### 7. Способы защиты от lost update

**Оптимистическая блокировка.** Поле `@Version`. При обновлении Hibernate добавляет `WHERE version = ?` и увеличивает версию. Если строку уже изменили, обновится 0 строк → `OptimisticLockException`. Нужен повтор операции.

**Пессимистическая блокировка.** `SELECT ... FOR UPDATE` через `@Lock(LockModeType.PESSIMISTIC_WRITE)`: другие транзакции ждут до конца нашей.

**Атомарный условный UPDATE.** Одно выражение делает и проверку, и изменение:

```sql
UPDATE seat SET booked = true WHERE id = ? AND booked = false;
-- число изменённых строк = 0 → место уже занято
```

**SERIALIZABLE + повтор.** PostgreSQL отслеживает зависимости и при конфликте отменяет одну транзакцию с ошибкой сериализации (SQLSTATE 40001), которую надо повторить.

Выбор: мало конфликтов — оптимистическая; много конфликтов или короткая критичная операция — пессимистическая или атомарный UPDATE.

**Типичная ошибка.** Делать «прочитать → проверить → записать» без блокировки или условия.

### 8. Идемпотентность и «вставить, если нет»

**Идемпотентность** — повторная обработка того же запроса/сообщения не меняет результат.

Check-then-act небезопасен: между проверкой и вставкой другой поток может вставить ту же запись.

```sql
CREATE TABLE processed (signature TEXT PRIMARY KEY);
INSERT INTO processed(signature) VALUES (?) ON CONFLICT DO NOTHING;
-- 0 вставленных строк → дубликат, пропускаем
```

Ловить исключение нарушения уникальности внутри той же транзакции опасно: в PostgreSQL транзакция после ошибки становится aborted, а в Spring она помечается rollback-only.

**Типичная ошибка.** Проверять `exists`, потом вставлять, без уникального ограничения.

### 9. readOnly, генерация id, батчи, сущности

- `readOnly = true` — подсказка: Hibernate ставит FlushMode.MANUAL (не делает dirty checking), можно оптимизировать маршрутизацию на реплику. Это не запрет записи на уровне БД сам по себе.
- **IDENTITY** получает id при INSERT, поэтому Hibernate не может группировать вставки в batch. **SEQUENCE** позволяет получить id заранее и делать batch insert (`hibernate.jdbc.batch_size`).
- **equals/hashCode у сущностей:** не использовать изменяемые поля; id до сохранения может быть `null`. Часто берут бизнес-ключ или реализуют осторожно с учётом прокси.
- **Каскады:** `CascadeType` распространяет операции (`PERSIST`, `REMOVE`...). `orphanRemoval` удаляет дочернюю сущность, убранную из коллекции. Владелец связи — сторона с внешним ключом (`mappedBy` — обратная сторона).

### 10. Границы транзакций

**Простыми словами.** Транзакция должна быть короткой и охватывать только операции с БД. Внешние вызовы (HTTP, Kafka, S3) внутри транзакции держат соединение и блокировки, а при откате внешний эффект не отменяется.

Для надёжной отправки событий используют **transactional outbox**: событие пишется в таблицу в той же транзакции, а отдельный процесс отправляет его.

Большие объёмы обрабатывают пачками, каждая в своей транзакции.

**Типичная ошибка.** Вызывать внешний сервис внутри `@Transactional`.

### Шпаргалка

| Тема | Что помнить |
|---|---|
| @Transactional | Работает через прокси; транзакция привязана к потоку через ThreadLocal |
| Откат по умолчанию | RuntimeException и Error — да; checked — нет (нужен rollbackFor) |
| Self-invocation | this.method() обходит прокси |
| Propagation | REQUIRED — присоединиться; REQUIRES_NEW — новая независимая |
| Dirty checking | Изменение managed-сущности сохраняется само при flush |
| FetchType | ManyToOne/OneToOne — EAGER; коллекции — LAZY |
| N+1 | JOIN FETCH, EntityGraph, batch size |
| Изоляция PostgreSQL | По умолчанию READ COMMITTED |
| Lost update | Потерянная запись; лечится @Version, FOR UPDATE, условным UPDATE, SERIALIZABLE |
| Идемпотентность | Уникальное ограничение + INSERT ... ON CONFLICT |
| IDENTITY vs SEQUENCE | IDENTITY мешает batch insert |

## Уровень 1 — база

### 1. [Открытый] Что делает @Transactional на самом деле

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Опишите путь вызова `orderService.place(...)` с `@Transactional` от контроллера до коммита: кто открывает транзакцию, где хранится соединение, как репозиторий «узнаёт», что он внутри транзакции, когда происходит commit/rollback.

### 2. [Код] Checked-исключение (слабое место)

**Где решать:** модуль `spring-transactions-jpa`, файл `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/TransferService.java`, метод `withdraw()`, тест `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest` (откат при checked-исключении)

```java
public class PaymentDeclinedException extends Exception {
    public PaymentDeclinedException(String m) { super(m); }
}

@Transactional
public void pay(Long orderId) throws PaymentDeclinedException {
    Order o = orders.findById(orderId).orElseThrow();
    o.setStatus(OrderStatus.PAID);
    if (!gateway.charge(o)) {
        throw new PaymentDeclinedException("declined");
    }
}
```
Платёж отклонён. Какой статус заказа будет в БД? Почему? Четыре способа исправить.

### 3. [Тест] Правила отката по умолчанию

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

При каких исключениях, вылетевших из `@Transactional`-метода (без `rollbackFor`), транзакция **откатится**?
- A) `IllegalStateException`
- B) `java.io.IOException`
- C) `java.sql.SQLException`
- D) `org.springframework.dao.DataIntegrityViolationException`
- E) `OutOfMemoryError`
- F) исключение, которое было поймано внутри метода и не проброшено

### 4. [Код] Self-invocation и REQUIRES_NEW (слабое место)

**Где решать:** модуль `spring-transactions-jpa`, файл `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/OrderPlacementService.java`, `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/AuditService.java`, `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/PaymentService.java`, метод `place()`, `record()`, `pay()`, тест `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest` (self-invocation и REQUIRES_NEW)

```java
@Service
public class TicketProcessor {
    @Transactional
    public void process(Long ticketId) {
        try {
            doProcess(ticketId);
        } catch (RuntimeException e) {
            logFailure(ticketId, e);   // хотим сохранить запись об ошибке даже при откате
            throw e;
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logFailure(Long ticketId, Exception e) {
        failures.save(new ProcessingFailure(ticketId, e.getMessage()));
    }
}
```
`doProcess` бросил исключение. Будет ли запись в `processing_failure`? Объясните механизм и исправьте.

### 5. [Открытый] Propagation

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Опишите REQUIRED, REQUIRES_NEW, NESTED, SUPPORTS, NOT_SUPPORTED, MANDATORY, NEVER. Чем физически REQUIRES_NEW отличается от NESTED? Какой скрытый риск у REQUIRES_NEW при маленьком пуле соединений?

### 6. [Код] Dirty checking

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Transactional
public void rename(Long id, String name) {
    Route r = routes.findById(id).orElseThrow();
    r.setName(name);
}                                   // (1) save() не вызывается

public void renameNoTx(Long id, String name) {
    Route r = routes.findById(id).orElseThrow();
    r.setName(name);
}                                   // (2) без @Transactional
```
Будет ли UPDATE в случаях (1) и (2)? Перечислите состояния сущности в JPA.

### 7. [Тест] FetchType по умолчанию

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Какие ассоциации по умолчанию EAGER в JPA?
- A) `@ManyToOne` B) `@OneToMany` C) `@OneToOne` D) `@ManyToMany` E) `@ElementCollection`

## Уровень 2 — middle

### 8. [Код] UnexpectedRollbackException

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Service
class OrderService {
    @Transactional
    public void placeOrder(Order order) {
        orderRepo.save(order);
        try {
            bonusService.addBonus(order.getUserId());
        } catch (RuntimeException e) {
            log.warn("bonus failed, ignoring", e);
        }
    }
}
@Service
class BonusService {
    @Transactional
    public void addBonus(Long userId) {
        // ...
        throw new IllegalStateException("bonus limit");
    }
}
```
Сохранится ли заказ? Что увидит вызывающий код? Почему `try/catch` «не помог»? Варианты исправления.

### 9. [Баг] Идемпотентный консьюмер (слабое место)

**Где решать:** модуль `kafka`, файл `kafka/src/main/java/dev/novera/trainer/kafkatrainer/PaymentApplier.java`, метод `apply()`, тест `./mvnw -pl kafka test -Dtest=KafkaTrainerTest` (идемпотентный консьюмер через inbox)

```java
@KafkaListener(topics = "payments")
@Transactional
public void handle(PaymentEvent e) {
    if (processedRepo.existsById(e.eventId())) {
        return;                        // уже обработано
    }
    accountService.credit(e.accountId(), e.amount());
    processedRepo.save(new ProcessedEvent(e.eventId()));
}
```
Код ревьюер назвал «идемпотентным». Почему это не так? Опишите сценарий двойного зачисления. Как сделать правильно? Помогает ли то, что сообщения с одинаковым ключом попадают в одну партицию?

### 10. [Код] Persistence context

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Transactional
public void demo() {
    Route a = em.find(Route.class, 1L);
    Route b = em.find(Route.class, 1L);
    System.out.println(a == b);
    a.setName("New");
    List<Route> list = em.createQuery("select r from Route r where r.name = 'New'", Route.class)
                         .getResultList();
    System.out.println(list.size());
}
```
Сколько SELECT уйдёт в БД при двух `find`? Что выведется? Почему JPQL-запрос «увидел» несохранённое имя?

### 11. [Код] N+1

**Где решать:** модуль `spring-transactions-jpa`, файл `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/CatalogQuery.java`, метод `itemNamesByOrder()`, тест `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest`

```java
@Entity class Order {
    @Id Long id;
    @OneToMany(mappedBy = "order") List<OrderItem> items;
}
@Transactional(readOnly = true)
public List<OrderDto> list() {
    return orderRepo.findAll().stream()
            .map(o -> new OrderDto(o.getId(), o.getItems().size()))
            .toList();
}
```
Сколько SQL-запросов для 100 заказов? Четыре способа исправить с компромиссами. Как обнаружить N+1 в тестах?

### 12. [Тест] JOIN FETCH и пагинация

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Query("select o from Order o join fetch o.items where o.status = :s")
Page<Order> findWithItems(@Param("s") Status s, Pageable p);
```
Что произойдёт?
- A) Hibernate сгенерирует `LIMIT/OFFSET` в SQL, всё эффективно.
- B) Hibernate загрузит **все** подходящие строки и применит пагинацию в памяти, записав предупреждение.
- C) Будет `MultipleBagFetchException`.
- D) Строк в странице может оказаться меньше из-за дубликатов.

Дожим: а если сделать `join fetch o.items join fetch o.payments` (оба `List`)?

### 13. [Открытый] LazyInitializationException и Open Session in View

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Когда возникает `LazyInitializationException`? Что делает `spring.jpa.open-in-view=true` (значение по умолчанию!) и почему его рекомендуют выключать?

### 14. [Код] save() с заданным id

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Entity class Ticket {
    @Id String id;            // присваиваем сами, @Version нет
    BigDecimal price;
}
@Transactional
public void create() {
    Ticket t = new Ticket("T-1", new BigDecimal("10.00"));
    ticketRepo.save(t);
    t.setPrice(new BigDecimal("12.00"));
}
```
Какие SQL выполнятся? Какая цена окажется в БД? Почему? Как исправить?

### 15. [Дизайн] Бронирование места: назовите аномалию (слабое место)

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/PessimisticSeatBooking.java`, `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/OptimisticSeatBooking.java`, `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/AtomicSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest` (три фикса lost update)

```java
@Transactional
public void book(long seatId, long orderId) {
    Seat s = seatRepo.findById(seatId).orElseThrow();
    if (s.getStatus() != SeatStatus.FREE) throw new SeatTakenException(seatId);
    s.setStatus(SeatStatus.BOOKED);
    s.setOrderId(orderId);
}
```
Два запроса на одно место приходят одновременно. Что произойдёт в PostgreSQL на READ COMMITTED (по шагам, с SQL)? **Как называется аномалия** — dirty read, non-repeatable read, phantom, lost update или write skew? Перечислите 4 способа исправления.

### 16. [Код] Оптимистическая блокировка + retry

**Где решать:** модуль `spring-transactions-jpa`, файл `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/BalanceService.java`, `spring-transactions-jpa/src/main/java/dev/novera/trainer/jpa/service/BalanceTx.java`, метод `deposit()`, `apply()`, тест `./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest` (повтор вне транзакции)

Добавьте в `Seat` оптимистическую блокировку. Какой SQL сгенерирует Hibernate при обновлении? Какое исключение получит проигравшая транзакция? Напишите retry так, чтобы он **работал** (где граница транзакции, где ретрай).

### 17. [Код] Пессимистическая блокировка

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/PessimisticSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Напишите метод репозитория с `@Lock(LockModeType.PESSIMISTIC_WRITE)`. Какой SQL уйдёт в PostgreSQL? Что делает вторая транзакция? Как не ждать бесконечно? Какие риски у этого подхода?

### 18. [Код] Атомарный условный UPDATE

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/AtomicSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Реализуйте бронирование одним SQL-запросом через Spring Data. Почему это решает гонку без явных блокировок? Что такое `clearAutomatically` и какая ловушка без него?

### 19. [Тест] readOnly = true

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что делает `@Transactional(readOnly = true)` с Hibernate и PostgreSQL?
- A) Hibernate не выполняет dirty checking и не делает flush изменений.
- B) Гарантирует, что метод не сможет изменить данные ни при каких условиях.
- C) Драйвер может пометить транзакцию как READ ONLY в БД; тогда UPDATE завершится ошибкой.
- D) Позволяет маршрутизировать запросы на реплику (при соответствующем DataSource).
- E) Отключает кэш первого уровня.

### 20. [Открытый] Генерация id и batch insert

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

IDENTITY vs SEQUENCE в Hibernate. Почему с IDENTITY не работает JDBC-батчинг вставок? Что такое `allocationSize` и pooled-оптимизатор? Какие настройки нужны для батчинга?

## Уровень 3 — глубина

### 21. [Баг] Внешние вызовы внутри транзакции

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```java
@Transactional
public void confirm(Long orderId) {
    Order o = orders.findByIdForUpdate(orderId);       // SELECT ... FOR UPDATE
    PaymentResult r = paymentClient.charge(o);          // HTTP, до 30 с
    o.setStatus(r.ok() ? PAID : FAILED);
    kafkaTemplate.send("orders", o.getId().toString(), new OrderConfirmed(o.getId()));
}
```
Найдите минимум четыре проблемы и предложите архитектуру получше.

### 22. [Баг] «Вставить, если нет» через исключение

**Где решать:** модуль `kafka`, файл `kafka/src/main/java/dev/novera/trainer/kafkatrainer/PaymentApplier.java`, метод `apply()`, тест `./mvnw -pl kafka test -Dtest=KafkaTrainerTest` (INSERT ... ON CONFLICT вместо ловли исключения)

```java
@Transactional
public void register(PaymentEvent e) {
    try {
        processedRepo.saveAndFlush(new ProcessedEvent(e.eventId())); // PK = event_id
    } catch (DataIntegrityViolationException dup) {
        log.info("duplicate {}", e.eventId());
        return;
    }
    accountService.credit(e.accountId(), e.amount());
}
```
Что произойдёт при дубликате в PostgreSQL? Что со стороны Spring? Как сделать правильно?

### 23. [Дожим] Оптимистическая или пессимистическая?

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

«Что выберете для бронирования мест?» → «А в момент старта продаж популярного поезда, когда на одно место 500 запросов?» → «А если нужно забронировать 4 места рядом одной операцией?» → «А SERIALIZABLE?» → «Какая ещё защита нужна, кроме кода?»

### 24. [Открытый] equals/hashCode у сущностей

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Почему `@Data` от Lombok на сущности опасен? Как правильно писать equals/hashCode для сущности с генерируемым id? Что сломается в `HashSet` в `@OneToMany`?

### 25. [Тест] Связи и каскады

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Какие утверждения верны?
- A) В двунаправленной связи `@OneToMany(mappedBy = "order")` владелец связи — сторона `@ManyToOne`.
- B) Если добавить `item` только в `order.getItems()`, не установив `item.setOrder(order)`, внешний ключ будет записан.
- C) `orphanRemoval = true` удалит `OrderItem` из БД, если убрать его из коллекции.
- D) `@OneToMany` без `mappedBy` и без `@JoinColumn` создаёт промежуточную join-таблицу.
- E) `CascadeType.REMOVE` на `@ManyToOne` — хорошая практика.

### 26. [Дизайн] Границы транзакций в пайплайне обработки билетов

**Где решать:** устно или на бумаге, схема + компромиссы

Пайплайн (как в Firebird Tours): сообщение из Kafka → разбор → загрузка оригинала в S3 → вызов хранимой процедуры, которая создаёт билет и пишет событие в outbox → коммит офсета. Где границы транзакций? Что будет, если упасть между каждой парой шагов? Как избежать «осиротевших» объектов в S3 и двойных билетов?

### 27. [Дожим] Миллион строк в одной транзакции

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

«Нужно пересчитать цену у 1 000 000 билетов через JPA» → «Что будет с памятью?» → «А с блокировками и WAL?» → «Как сделать правильно?»

### 28. [Открытый] Уровень изоляции через @Transactional

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Как работает `@Transactional(isolation = Isolation.REPEATABLE_READ)` с JPA? Что случится, если внутренний метод с другим уровнем изоляции присоединяется к внешней транзакции? Что нужно сделать в коде при использовании REPEATABLE READ/SERIALIZABLE в PostgreSQL?

---

## Ответы и разбор {: .answers}

### 1. Механизм @Transactional

**Коротко**

`@Transactional` не пишет слова «начать» и «закончить» транзакцию в ваш код. Spring делает это вокруг вашего метода через прокси — «обёртку», которая стоит перед настоящим объектом и перехватывает вызовы.

**На пальцах**

Представьте охранника на входе в комнату. Он встречает каждого, кто входит: открывает дверь (транзакцию), пропускает внутрь, а на выходе решает: всё хорошо — закрыть сделку (commit), случилась ошибка — отменить всё (rollback). Вы работаете внутри комнаты и про охранника не думаете.

**Как это работает**

1. Контроллер вызывает не ваш `OrderService` напрямую, а его **прокси** — CGLIB-подкласс, то есть класс, который Spring сгенерировал как наследника вашего.
2. Внутри прокси работает `TransactionInterceptor`. Он читает параметры аннотации (`TransactionAttributeSource`): propagation, readOnly и так далее.
3. Он просит `PlatformTransactionManager.getTransaction()` открыть транзакцию. Для JPA это `JpaTransactionManager`: он создаёт `EntityManager`, берёт JDBC-соединение из пула (HikariCP) и делает `setAutoCommit(false)`.
4. EntityManager и соединение **привязываются** к текущему потоку через `TransactionSynchronizationManager`. Это карты ресурсов, лежащие в `ThreadLocal` — «кармане», который есть у каждого потока свой.
5. Прокси вызывает ваш реальный метод.
6. Репозитории работают через общий прокси EntityManager (shared EntityManager). Он ищет в этом `ThreadLocal` EntityManager текущей транзакции. Так репозиторий «узнаёт», что он внутри транзакции.
7. После выхода из метода:
    - вышли нормально → `commit`: сначала flush persistence context (изменения уходят в БД как SQL), потом `COMMIT`;
    - вылетело исключение → проверяются правила отката, и решается: `rollback` или `commit`.
8. В конце ресурсы отвязываются от потока, а соединение возвращается в пул.

**Что сказать на собесе / глубже**

Из механизма следуют две важные вещи:

- Транзакция привязана к **потоку**. Она не переходит в другой поток: в `@Async` или `CompletableFuture` новый поток работает без этой транзакции.
- Механизм работает только при вызове **через прокси**. Вызов через `this` внутри того же класса идёт мимо прокси — это задача 4.

### 2. Checked-исключение

**Коротко**

В БД будет **PAID**. `PaymentDeclinedException` — checked-исключение (то, которое компилятор заставляет объявить или поймать). А на checked-исключения Spring по умолчанию **не откатывает** транзакцию, а коммитит её.

**На пальцах**

Вы записали в блокнот «оплачено», потом касса сказала «карта отклонена», и вы выбросили блокнот со злости. Но запись в блокноте уже есть, и при закрытии дня её перенесут в журнал. Так и здесь: статус PAID уже выставлен, а коммит переносит его в БД.

**Как это работает**

1. Метод загружает заказ и ставит `o.setStatus(OrderStatus.PAID)`. Заказ — managed-сущность (отслеживается Hibernate).
2. `gateway.charge(o)` возвращает `false`, и метод бросает `PaymentDeclinedException`.
3. Исключение доходит до транзакционного прокси. Тот смотрит на его тип.
4. По умолчанию Spring откатывает только на `RuntimeException` и `Error`.
5. `PaymentDeclinedException extends Exception` — это checked-исключение, поэтому Spring делает **commit**.
6. При коммите срабатывает dirty checking: Hibernate видит изменённый статус и записывает `status = PAID`, хотя денег нет.

Почему так задумано: это историческое наследие EJB. Там checked-исключение считалось «бизнес-исходом», о котором вызывающий должен узнать, а не системной ошибкой, после которой данные надо откатить.

**Что сказать на собесе / глубже**

Четыре способа исправить:

1. Явно указать, что откатывать: `@Transactional(rollbackFor = Exception.class)` (или конкретный класс исключения).
2. Сделать исключение unchecked: `extends RuntimeException`. Это современный стиль.
3. Spring 6.2+: включить откат на все исключения глобально — `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)`. Документация прямо это рекомендует, особенно для Kotlin.
4. Исправить логику: менять статус только **после** успешного списания. А внешний вызов лучше вообще вынести из транзакции (задача 21).

Детали для сильного ответа:

- объяснить не только «как починить», но и почему так задумано;
- `rollbackFor` действует и на подклассы указанного исключения.

### 3. Правила отката

**Коротко**

Откатят транзакцию: **A, D, E**. Остальные — нет.

- **A) `IllegalStateException`** — да: это `RuntimeException`.
- **B) `java.io.IOException`** — нет: это checked-исключение, будет commit.
- **C) `java.sql.SQLException`** — нет: тоже checked (**SQLException — checked!**), будет commit.
- **D) `org.springframework.dao.DataIntegrityViolationException`** — да: это часть runtime-иерархии `DataAccessException`, в которую Spring переводит ошибки JDBC/JPA.
- **E) `OutOfMemoryError`** — да: `Error` тоже вызывает откат.
- **F) пойманное внутри и не проброшенное исключение** — нет: интерцептор его не видит, будет commit.

**На пальцах**

Прокси стоит «на пороге» метода. Он видит только то, что вылетело наружу. Если ошибку поймали внутри, для прокси её как будто не было — он спокойно коммитит.

**Как это работает**

1. Правило по умолчанию: откат на `RuntimeException` и `Error`.
2. Checked-исключения (всё, что наследует `Exception`, но не `RuntimeException`) по умолчанию ведут к commit.
3. Исключение, пойманное внутри метода и не проброшенное, до прокси не доходит → commit.

**Что сказать на собесе / глубже**

Оговорка к F: commit будет, если только кто-то внутри не пометил транзакцию как rollback-only. Так бывает, когда исключение пролетело через прокси вложенного транзакционного метода (см. задачу 8).

### 4. Self-invocation и REQUIRES_NEW

**Коротко**

Записи **не будет**. `logFailure` вызывается через `this`, то есть мимо прокси, поэтому `REQUIRES_NEW` просто не срабатывает. Метод выполняется в той же транзакции, что и `process`, и откатывается вместе с ней.

**На пальцах**

Охранник (прокси) стоит только у входной двери. Когда один сотрудник внутри комнаты зовёт другого внутри той же комнаты, охранник об этом не знает и ничего не делает. Поэтому «отдельная комната для журнала ошибок» так и не открывается.

**Как это работает**

1. `process` идёт через прокси → открывается транзакция.
2. `doProcess` бросает `RuntimeException`, `process` его ловит и вызывает `logFailure(ticketId, e)`.
3. Вызов идёт как `this.logFailure(...)` → мимо прокси → `REQUIRES_NEW` игнорируется.
4. Вставка в `processing_failure` происходит в **той же** транзакции, что и `process`.
5. Затем `throw e` → откат всей транзакции, включая вставку в `processing_failure`.

**Что сказать на собесе / глубже**

Исправление: вынести `logFailure` в отдельный бин (`FailureLogger`) и вызывать через него.

- Вызов другого бина идёт через его прокси.
- Прокси приостановит внешнюю транзакцию и откроет новую на **другом соединении**.
- Новая транзакция закоммитится независимо от отката внешней.

Альтернативы (хуже, но рабочие):

- self-injection — внедрить в бин ссылку на самого себя и вызывать через неё;
- `TransactionTemplate` с `PROPAGATION_REQUIRES_NEW` — программное управление. Явно и прозрачно, тоже хороший вариант.

Дополнительная тонкость: внутри REQUIRES_NEW другой persistence context. Поэтому сущности из внешней транзакции там нельзя использовать как managed.

### 5. Propagation

**Коротко**

Propagation — это правило, что делать с транзакцией, если метод уже вызван внутри другой транзакции: присоединиться к ней, открыть новую, работать без неё или бросить ошибку.

**На пальцах**

Это как прийти в гости. Можно присоединиться к уже накрытому столу (REQUIRED). Можно попросить отдельный столик и не зависеть от хозяев (REQUIRES_NEW). Можно просто временно «выйти из-за стола» на время своего дела (NESTED).

**Как это работает**

| Тип | Есть внешняя транзакция | Нет внешней |
|---|---|---|
| REQUIRED (по умолч.) | присоединиться | создать |
| REQUIRES_NEW | приостановить внешнюю, создать новую | создать |
| NESTED | savepoint внутри внешней | создать |
| SUPPORTS | присоединиться | без транзакции |
| NOT_SUPPORTED | приостановить, выполнить без транзакции | без транзакции |
| MANDATORY | присоединиться | исключение |
| NEVER | исключение | без транзакции |

Чем физически отличаются REQUIRES_NEW и NESTED:

1. **REQUIRES_NEW** — **отдельная физическая транзакция и отдельное соединение**. Её коммит не зависит от внешней (и наоборот).
2. **NESTED** — то же соединение, внутри которого ставится `SAVEPOINT` (точка сохранения). Откат вложенной части — это `ROLLBACK TO SAVEPOINT`, но коммит происходит только вместе с внешней.

**Что сказать на собесе / глубже**

- NESTED полноценно работает с `DataSourceTransactionManager`/JDBC. С JPA откат к savepoint не откатывает состояние persistence context, поэтому использовать NESTED с JPA нужно осторожно.
- Скрытый риск REQUIRES_NEW при маленьком пуле соединений: каждая внешняя транзакция держит своё соединение и просит **второе**.
    1. Пул из 10 соединений, пришло 10 параллельных запросов.
    2. Все 10 соединений заняты внешними транзакциями.
    3. Все 10 ждут второе соединение, но взять его неоткуда.
    4. Получается **deadlock пула** — до `connectionTimeout` (в Hikari по умолчанию 30 с).
- Решение: размер пула с запасом или не вкладывать REQUIRES_NEW в горячих путях.

### 6. Dirty checking

**Коротко**

(1) UPDATE **будет**, хотя `save()` не вызывается: внутри транзакции Hibernate сам замечает изменение. (2) UPDATE **не будет**: без транзакции изменение некому сохранить.

**На пальцах**

Hibernate работает как внимательный кладовщик. Когда вы берёте вещь со склада, он фотографирует её. Перед закрытием смены он сравнивает вещь с фото. Если что-то изменилось, он записывает это в журнал — делает UPDATE. Без «смены» (транзакции) сравнивать и записывать некому.

**Как это работает**

Случай (1), с `@Transactional`:

1. `findById` загружает `r`, и `r` становится **managed** — сущностью, которую отслеживает persistence context.
2. При загрузке Hibernate делает снимок (snapshot) состояния.
3. `r.setName(name)` меняет объект в памяти.
4. При flush перед коммитом Hibernate сравнивает текущее состояние со снимком (это и есть dirty checking — «проверка на грязь», то есть на изменения) и генерирует UPDATE.
5. `save()` для managed-сущности не нужен: с точки зрения SQL такой вызов ничего не добавляет.

Случай (2), без `@Transactional`:

1. `findById` выполняется в собственной короткой транзакции репозитория.
2. После неё persistence context закрыт, и сущность становится **detached** — «отсоединённой».
3. `r.setName(name)` меняет объект, но за ним никто не следит — изменения никуда не уходят.
4. Даже с `open-in-view=true` EntityManager жив до конца запроса, но транзакции нет → flush тоже не произойдёт.

**Что сказать на собесе / глубже**

Состояния сущности в JPA:

- **transient** — новая сущность, ещё не связана с контекстом;
- **managed** — в persistence context, изменения отслеживаются;
- **detached** — была managed, но контекст закрыт или вызван `detach`/`clear`;
- **removed** — помечена на удаление, которое выполнится при flush.

### 7. FetchType

**Коротко**

По умолчанию EAGER — **A и C**: `@ManyToOne` и `@OneToOne`.

- **A) `@ManyToOne`** — EAGER.
- **B) `@OneToMany`** — LAZY.
- **C) `@OneToOne`** — EAGER.
- **D) `@ManyToMany`** — LAZY.
- **E) `@ElementCollection`** — LAZY.

**На пальцах**

Связи «к одному» (`*ToOne`) ведут к одному объекту, и JPA по умолчанию грузит его сразу. Связи «ко многим» могут привести к сотням строк, поэтому их по умолчанию грузят только по требованию (LAZY).

**Как это работает**

1. EAGER означает, что связанный объект загружается вместе с владельцем.
2. LAZY означает, что связанный объект загружается при первом обращении к нему.
3. Правило по умолчанию: EAGER у `*ToOne` (A, C), LAZY у коллекций (B, D, E).

**Что сказать на собесе / глубже**

Практика:

- явно ставить `fetch = FetchType.LAZY` на `@ManyToOne`/`@OneToOne`;
- нужные связи подгружать запросом: `JOIN FETCH` или `@EntityGraph`.

Почему так: EAGER нельзя «выключить» в конкретном запросе, и он легко порождает N+1 на JPQL-запросах.

### 8. UnexpectedRollbackException

**Коротко**

Заказ **не сохранится**. Вызывающий код получит **`UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`**. `try/catch` «не помог», потому что к моменту, когда мы поймали исключение, общая транзакция уже была помечена «только откат».

**На пальцах**

Два сотрудника работают в одной комнате над одной сделкой. Второй (бонус) спотыкается, и охранник вешает на дверь табличку «эту сделку отменить». Первый сотрудник (заказ) успокаивает: «ничего страшного» — и продолжает. Но табличка уже висит, и на выходе охранник всё равно отменяет сделку и сообщает: «Сделка отменена, хотя вы думали, что всё сохранено».

**Как это работает**

1. `placeOrder` открывает транзакцию и сохраняет заказ.
2. `addBonus` с REQUIRED (значение по умолчанию) **присоединяется** к транзакции `placeOrder`. Это одна общая транзакция.
3. `addBonus` бросает `IllegalStateException`.
4. Исключение пролетает через прокси `addBonus`. Его `TransactionInterceptor` решает откатить транзакцию.
5. Но транзакция не его — он к ней присоединился. Поэтому сам откатить он не может и лишь помечает общую транзакцию **rollback-only** (так работает `globalRollbackOnParticipationFailure = true`).
6. `placeOrder` ловит исключение и пишет в лог «ignoring». Но флаг уже стоит.
7. Метод `placeOrder` заканчивается, менеджер пытается сделать коммит и видит флаг.
8. Он откатывает всё и бросает `UnexpectedRollbackException`, чтобы вы не думали, что данные закоммитились.

**Что сказать на собесе / глубже**

Варианты исправления:

- Бонус — независимое действие → `addBonus` с `REQUIRES_NEW`: его сбой не трогает заказ. Или делать бонус асинхронно после коммита (событие/outbox).
- Бонус не должен вызывать откат → `noRollbackFor = BonusLimitException.class` на `addBonus`. При этом обязательно продумать, что станет с его частичными изменениями.
- Проверять условие до вызова, а не управлять потоком выполнения через исключения.

Та же ловушка бывает с методами Spring Data (`SimpleJpaRepository` сам `@Transactional`): если поймать исключение из `saveAndFlush`, транзакция уже rollback-only (задача 22).


### 9. Идемпотентный консьюмер

**Коротко**

Код не идемпотентен. Он сначала проверяет «обрабатывали ли уже?», а потом действует. Если два одинаковых сообщения обрабатываются одновременно, обе проверки скажут «нет» — и деньги зачислятся дважды.

**На пальцах**

Два кассира одновременно смотрят в журнал: «Билет №5 уже выдан?» Оба видят «нет» и оба выдают билет. Потом оба пишут в журнал «выдан». Проверка и действие были раздельными, и между ними успел вклиниться второй кассир.

**Как это работает**

Это классический **check-then-act**: «проверил — сделал».

1. Проверка `existsById` и вставка — две отдельные операции, между ними нет блокировки.
2. На READ COMMITTED (уровень изоляции PostgreSQL по умолчанию) приходят две транзакции с одинаковым `eventId`. Дубль может появиться по разным причинам:
    - дубль от продюсера;
    - повторная доставка после ребаланса;
    - ретрай после таймаута коммита офсета;
    - два инстанса во время перехода партиции.
3. Обе транзакции выполняют `SELECT` → «не найдено».
4. Обе зачисляют деньги.
5. Обе делают `INSERT`.
6. Если на `event_id` есть PK/UNIQUE, вторая вставка упадёт **при коммите/flush**. Но:
    - если `credit` — отдельная транзакция или внешний вызов, деньги уже ушли;
    - если всё в одной транзакции, вторая откатится целиком. Это уже лучше, но это «защита по счастливой случайности», и консьюмер получит ошибку → ретраи → DLT (очередь «мёртвых» сообщений).

**Что сказать на собесе / глубже**

Правильно — «сначала атомарно застолбить, потом делать», и всё в **одной транзакции** с бизнес-изменением:
```java
@Modifying
@Query(value = "insert into processed_event(event_id, processed_at) values (:id, now()) " +
               "on conflict (event_id) do nothing", nativeQuery = true)
int tryInsert(@Param("id") UUID id);

@Transactional
public void handle(PaymentEvent e) {
    if (processedRepo.tryInsert(e.eventId()) == 0) return;   // дубль — уже обработан или обрабатывается
    accountService.credit(e.accountId(), e.amount());        // в той же транзакции
}
```
Как ведёт себя конкурентный дубль на `INSERT ... ON CONFLICT`:

1. Он **ждёт** коммита первой транзакции, потому что упирается в уникальный индекс.
2. Если первая закоммитилась → он получает 0 строк и выходит.
3. Если первая откатилась → он вставляет запись сам и обрабатывает событие.

Источник истины — уникальное ограничение в БД, а не `if` в Java.

Альтернатива — естественная идемпотентность самой операции: `UPDATE account SET balance = balance + :a WHERE ...` плюс уникальный ключ операции в таблице проводок (`UNIQUE(payment_id)`).

Помогает ли ключ партиции? Частично:

- Сообщения с одним ключом идут в одну партицию.
- В одной consumer group в каждый момент их обрабатывает один поток **последовательно**. Это снижает вероятность параллельной обработки дублей.
- Но дубли это **не** устраняет. At-least-once доставка («хотя бы один раз») повторит сообщение после сбоя до коммита офсета.
- А во время ребаланса старый владелец партиции может ещё дорабатывать батч, когда новый уже начал.

Коротко: ключ → порядок, уникальное ограничение → идемпотентность.

### 10. Persistence context

**Коротко**

При двух `find` в БД уйдёт **один** SELECT. Выведется `true`, а потом `1`. JPQL-запрос увидел новое имя, потому что Hibernate перед ним сам отправил изменение в БД.

**На пальцах**

Persistence context — это рабочий стол, на котором лежат уже вынутые из архива документы. Если попросить тот же документ второй раз, его дадут с этого же стола, а не пойдут в архив снова. А если вы что-то исправили на документе, перед следующим поиском по архиву клерк сначала отнесёт исправление в архив, чтобы поиск нашёл актуальное.

**Как это работает**

1. Первый `em.find(Route.class, 1L)` идёт в БД — это один SELECT.
2. Второй `find` возвращает объект из кэша первого уровня. Это identity map: одна строка = один объект в пределах контекста. Поэтому `a == b` → `true`.
3. `a.setName("New")` меняет объект в памяти, в БД пока старое имя.
4. Перед выполнением JPQL-запроса с FlushMode.AUTO Hibernate делает **flush** изменённых сущностей, если запрос затрагивает их таблицы. Так запрос видит изменения своей же транзакции.
5. UPDATE уходит в БД до SELECT (но не коммитится).
6. Запрос находит маршрут с именем 'New' → `list.size()` = `1`.

**Что сказать на собесе / глубже**

- Кэш первого уровня работает только для `find`/`getReference` по id.
- JPQL всегда идёт в БД.
- Результаты JPQL затем «склеиваются» с уже управляемыми объектами: значения из БД **не** перезаписывают managed-сущности.

### 11. N+1

**Коротко**

Будет **101 запрос**: один за списком заказов и ещё по одному за позициями каждого из 100 заказов. Это и называют N+1: 1 запрос за списком + N запросов за связанными данными.

**На пальцах**

Вы взяли в библиотеке список из 100 книг, а потом для каждой книги отдельно ходите к полке, чтобы узнать число страниц. Разумнее было бы взять все данные за один-два похода.

**Как это работает**

1. `orderRepo.findAll()` выполняет 1 запрос и загружает 100 заказов.
2. `items` — ленивая (`@OneToMany` по умолчанию LAZY) коллекция.
3. При первом обращении `o.getItems().size()` для каждого заказа уходит отдельный SELECT.
4. Итого 1 + 100 = 101 запрос.

**Что сказать на собесе / глубже**

Четыре способа исправить:

1. `@Query("select distinct o from Order o left join fetch o.items")` — один запрос.
    - Минус: декартово произведение строк и проблемы с пагинацией (задача 12).
    - В Hibernate 6 дубли корневых сущностей удаляются автоматически, поэтому `distinct` не обязателен.
2. `@EntityGraph(attributePaths = "items")` на методе репозитория — то же самое, только декларативно.
3. `@BatchSize(size = 50)` на коллекции или глобально `hibernate.default_batch_fetch_size=50`.
    - Коллекции грузятся пачками: `where order_id in (?, ?, ...)`.
    - Итого 1 + ⌈100/50⌉ = 3 запроса, и это дружит с пагинацией.
    - Хороший глобальный дефолт.
4. **DTO-проекция**: `select new com.x.OrderDto(o.id, count(i)) from Order o left join o.items i group by o.id`.
    - Самое эффективное для чтения: никаких сущностей и dirty checking.

Как обнаружить N+1:

- в тестах — логировать SQL и считать запросы: `hibernate.generate_statistics`, `datasource-proxy`, библиотеки вроде `db-util`/`Hypersistence Utils` с проверкой (assert) числа запросов;
- в проде — APM/трейсинг: видно много одинаковых коротких SELECT в одном span.

### 12. JOIN FETCH и пагинация

**Коротко**

Правильный ответ — **B**.

- **A) `LIMIT/OFFSET` в SQL** — нет: при fetch-join коллекции Hibernate так не делает.
- **B) загрузит все строки и применит пагинацию в памяти, с предупреждением** — да.
- **C) `MultipleBagFetchException`** — нет: тут fetch только одной коллекции.
- **D) строк в странице меньше из-за дубликатов** — нет: Hibernate сам убирает дубли корневых сущностей, но пагинирует в памяти.

**На пальцах**

Вы просите «первые 10 заказов вместе с их позициями». Но join выдаёт по строке на каждую позицию: у одного заказа их может быть 5. Если отрезать первые 10 строк, получатся не 10 заказов, а, например, 3. Поэтому Hibernate забирает всё и режет уже готовые заказы у себя.

**Как это работает**

1. Fetch-join коллекции размножает строки: одна строка результата на каждую позицию заказа.
2. SQL `LIMIT` резал бы строки join'а, а не заказы.
3. Поэтому Hibernate выбирает все подходящие строки и пагинирует в памяти.
4. При этом он пишет предупреждение: `HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory`.
5. На больших таблицах это может привести к OOM.

**Что сказать на собесе / глубже**

- Предупреждение можно превратить в ошибку: `hibernate.query.fail_on_pagination_over_collection_fetch=true`.
- Для `Page` нужен ещё count-запрос (`countQuery` без fetch).
- Правильно — **двухшаговый** подход:
    1. взять страницу id: `select o.id from Order o where ... order by ...` с пагинацией;
    2. загрузить эти заказы с позициями: `select o from Order o join fetch o.items where o.id in :ids`.
- Либо использовать `@BatchSize`.

Дожим: если сделать `join fetch o.items join fetch o.payments` (оба `List`):

- будет **`MultipleBagFetchException: cannot simultaneously fetch multiple bags`**;
- bag — это неупорядоченная коллекция, в которой могут быть дубли. Декартово произведение двух таких коллекций не разобрать;
- не лечите это заменой на `Set` бездумно — получите декартово произведение N×M строк;
- правильно: один fetch за запрос, а вторую коллекцию грузить отдельным запросом или через batch fetching.

### 13. LazyInitializationException и OSIV

**Коротко**

`LazyInitializationException` возникает, когда код обращается к ленивой связи, а сессия уже закрыта. Open Session in View (OSIV) держит сессию открытой до конца HTTP-запроса, поэтому ошибка не возникает, но появляются другие проблемы.

**На пальцах**

Ленивая связь — это записка «спросить у архива». Пока архив (сессия) открыт, по записке принесут данные. Если архив уже закрыт, записка бесполезна — это и есть исключение. OSIV — это договорённость держать архив открытым, пока не уйдёт весь ответ. Удобно, но архивариус всё это время занят.

**Как это работает**

1. Ленивый прокси или коллекция не загружены.
2. Код обращается к ним, когда сессия (persistence context) уже закрыта.
3. Загрузить данные неоткуда → `LazyInitializationException`.
4. Типичное место — контроллер или сериализатор Jackson после выхода из `@Transactional`-сервиса.

Что делает OSIV (`OpenEntityManagerInViewInterceptor`): держит EntityManager открытым до конца HTTP-запроса → lazy-загрузка работает в контроллере и при сериализации.

**Что сказать на собесе / глубже**

Почему OSIV рекомендуют выключать:

- соединение с БД может удерживаться на всё время запроса, включая рендер и медленные внешние вызовы → под нагрузкой исчерпывается пул;
- скрытые N+1 запросы в слое представления, вне транзакции (каждый — в autocommit);
- размытая ответственность: что загружать, решает Jackson.

Spring Boot по умолчанию включает OSIV и пишет предупреждение при старте.

Правильно: `open-in-view=false`, явные fetch-планы (какие связи грузить) и DTO на выходе из сервиса.

### 14. save() с заданным id

**Коротко**

Выполнятся `SELECT` по id, а при коммите — `INSERT` с ценой 10.00. В БД окажется **10.00**, а не 12.00, потому что `save()` здесь делает merge, а `t` так и не становится управляемым объектом.

**На пальцах**

Вы отдали в архив копию документа, а архив сделал свою копию и работает с ней. Вы потом исправили свою копию, но архив следит только за своей — ваше исправление никто не заметит.

**Как это работает**

1. `SimpleJpaRepository.save` вызывает `em.persist`, если `isNew(entity)`, иначе `em.merge`.
2. Правило `isNew` по умолчанию: сущность новая, если id == null (для примитива — 0) или, если есть `@Version` обёрточного типа, version == null.
3. Здесь id задан (`"T-1"`), версии нет → сущность считается не новой → **merge**.
4. `merge` проверяет, есть ли такая строка в БД → `SELECT` по id.
5. `merge` копирует состояние в **другой** managed-экземпляр и возвращает его. `t` остаётся не управляемым.
6. `t.setPrice(12)` никто не отслеживает.
7. При коммите `INSERT ... price = 10.00`.

**Что сказать на собесе / глубже**

Как исправить:

- использовать результат: `t = ticketRepo.save(t)` — вернётся managed-экземпляр;
- реализовать `Persistable<String>` с флагом `isNew` (`@Transient boolean isNew = true`, сбрасывается в `@PostPersist/@PostLoad`) → будет persist без лишнего SELECT;
- добавить `@Version Long version`: null → сущность считается новой;
- использовать генерируемый id.

### 15. Бронирование: аномалия

**Коротко**

Оба клиента получат «успешно забронировано», но место достанется только второму. Аномалия называется **lost update** — потерянное обновление: запись первого клиента затирается записью второго.

**На пальцах**

Два человека одновременно смотрят на табло: «Место 7 свободно». Оба идут к кассе. Первый платит и бронирует место. Второй тоже платит и бронирует то же место поверх первого. Первый остаётся с чеком, но без места.

**Как это работает**

Шаги на READ COMMITTED (T1 — заказ 1, T2 — заказ 2):

1. T1: `SELECT * FROM seat WHERE id=7` → FREE.
2. T2: `SELECT * FROM seat WHERE id=7` → FREE (T1 ещё ничего не записал).
3. T1: flush → `UPDATE seat SET status='BOOKED', order_id=1 WHERE id=7` → строка заблокирована T1. COMMIT.
4. T2: `UPDATE seat SET status='BOOKED', order_id=2 WHERE id=7` — ждала блокировку T1. После коммита T1 она перечитывает строку, условие `WHERE id=7` по-прежнему истинно → обновляет. COMMIT.

Итог: `order_id = 2`, но **оба** клиента получили «успешно забронировано», а у первого места на самом деле нет.

Почему именно lost update:

- обе транзакции прочитали одно значение и записали изменения, основанные на нём;
- запись T1 затёрта записью T2.

Почему не другие аномалии:

- **не non-repeatable read**: там *одна* транзакция дважды читает строку и видит разные значения. Здесь каждая транзакция читает один раз;
- **не dirty read**: в PostgreSQL его нет вообще;
- **не phantom**: фантом — это когда повторный запрос по условию возвращает новые строки;
- **не write skew**: там транзакции читают пересекающееся множество, а пишут **разные** строки. Пример: «в вагоне не больше 2 мест на один заказ» — каждая транзакция считает места и вставляет свою строку.

**Что сказать на собесе / глубже**

Четыре способа исправления (подробно — задачи 16–18):

1. **Пессимистическая блокировка:** `SELECT ... FOR UPDATE` (`@Lock(PESSIMISTIC_WRITE)`) → T2 ждёт и после коммита T1 видит BOOKED.
2. **Оптимистическая блокировка:** `@Version` → `UPDATE ... WHERE id=7 AND version=3` у T2 обновит 0 строк → `OptimisticLockException` → retry → увидит BOOKED → `SeatTakenException`.
3. **Атомарный условный UPDATE:** `UPDATE seat SET status='BOOKED', order_id=:o WHERE id=:id AND status='FREE'` → у T2 0 строк. После ожидания блокировки PostgreSQL **перепроверяет** WHERE по новой версии строки.
4. **REPEATABLE READ / SERIALIZABLE + retry:** T2 получит `ERROR: could not serialize access due to concurrent update` (SQLSTATE 40001) → повтор всей транзакции.


### 16. @Version + retry

**Коротко**

Добавляем в `Seat` поле `@Version`. При обновлении Hibernate проверяет, что версия не изменилась. Проигравшая транзакция получает исключение оптимистической блокировки. Повторять попытку нужно **снаружи** транзакции, в отдельном бине.

**На пальцах**

У документа есть номер редакции. Вы взяли редакцию 3 и вносите правки. При сдаче архивариус смотрит: если документ всё ещё редакции 3, он принимает правки и делает редакцию 4. Если кто-то уже успел сделать редакцию 4, ваши правки не принимают — придётся взять свежую версию и попробовать снова.

**Как это работает**

```java
@Entity
class Seat {
    @Id Long id;
    @Enumerated(EnumType.STRING) SeatStatus status;
    Long orderId;
    @Version Long version;
}
```
1. При загрузке Hibernate запоминает версию строки, например 3.
2. При flush он генерирует SQL: `UPDATE seat SET status=?, order_id=?, version=4 WHERE id=? AND version=3`.
3. Если конкурент уже изменил строку, версия не совпадёт и обновится 0 строк.
4. Тогда Hibernate бросает `OptimisticLockException` (`StaleObjectStateException`).
5. Spring транслирует его в **`ObjectOptimisticLockingFailureException`** (подкласс `OptimisticLockingFailureException`).
6. Обычно это происходит **при коммите**, то есть уже после выхода из вашего метода. Поэтому ловить исключение внутри метода бесполезно.

**Что сказать на собесе / глубже**

Retry должен быть **снаружи** транзакции: каждая попытка идёт с новым persistence context и свежим чтением.
```java
@Service
class BookingFacade {
    private final BookingService bookingService; // отдельный бин с @Transactional book(...)
    @Retryable(retryFor = OptimisticLockingFailureException.class,
               maxAttempts = 3, backoff = @Backoff(delay = 20, multiplier = 2, random = true))
    public void book(long seatId, long orderId) {
        bookingService.book(seatId, orderId);
    }
}
```
- Нужен `@EnableRetry`. Альтернатива — цикл с `TransactionTemplate`.
- Ретрай внутри того же `@Transactional` не работает: транзакция уже rollback-only, а persistence context содержит устаревшую сущность.
- При повторе сервис прочитает BOOKED и бросит `SeatTakenException` — это бизнес-ответ «место занято».

Компромисс («чем платим»): нет ожидания блокировок, это хорошо при **низкой** конкуренции. При высокой конкуренции будет лавина ретраев.

### 17. Пессимистическая блокировка

**Коротко**

Мы сразу блокируем строку места на чтении (`SELECT ... FOR UPDATE`). Вторая транзакция ждёт, пока первая закончит, и потом видит уже актуальное состояние — BOOKED.

**На пальцах**

Это как взять единственный ключ от примерочной. Пока вы внутри, второй покупатель стоит у двери. Когда вы выходите, он заходит и видит, что вещь уже куплена.

**Как это работает**

```java
public interface SeatRepository extends JpaRepository<Seat, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "0")) // NOWAIT, опционально
    @Query("select s from Seat s where s.id = :id")
    Optional<Seat> findByIdForUpdate(@Param("id") Long id);
}
```
1. SQL: `select ... from seat s where s.id=? for update`.
    - С hint 0 → `for update nowait`.
    - Значение `-2` в Hibernate → `skip locked`.
    - `PESSIMISTIC_READ` → `for share`.
2. Метод должен вызываться в транзакции, иначе будет `TransactionRequiredException`.
3. T1 читает строку с `FOR UPDATE` и блокирует её.
4. T2 **ждёт** на своём SELECT, пока T1 не завершится.
5. После коммита T1 транзакция T2 читает уже BOOKED и получает «место занято».

Как не ждать бесконечно:

- `NOWAIT` — сразу ошибка `55P03 lock_not_available`;
- `SET LOCAL lock_timeout = '3s'` в транзакции или глобальный `lock_timeout` для роли;
- плюс `@Transactional(timeout = ...)`.

**Что сказать на собесе / глубже**

Риски подхода:

- удержание блокировок во время долгой работы — нельзя делать внешние вызовы под `FOR UPDATE`;
- дедлоки, если несколько строк блокируются в разном порядке. Блокируйте в порядке id: `where id in (...) order by id for update`;
- снижение пропускной способности на «горячих» строках;
- исчерпание пула соединений транзакциями, которые ждут.

### 18. Атомарный условный UPDATE

**Коротко**

Проверка «место свободно» и запись «занято» делаются одним SQL-запросом. База сама не даст двум транзакциям одновременно изменить одну строку, поэтому гонки нет.

**На пальцах**

На табло мест есть кнопка «занять», которая срабатывает, только если место свободно. Нажали оба — сработает только у первого. Второму кнопка ответит «уже занято», потому что к моменту его нажатия место уже не свободно.

**Как это работает**

```java
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("update Seat s set s.status = 'BOOKED', s.orderId = :orderId " +
       "where s.id = :seatId and s.status = 'FREE'")
int tryBook(@Param("seatId") long seatId, @Param("orderId") long orderId);

@Transactional
public void book(long seatId, long orderId) {
    if (seatRepo.tryBook(seatId, orderId) == 0) throw new SeatTakenException(seatId);
}
```
1. Проверка и запись — **одна** операция в БД.
2. UPDATE берёт блокировку строки.
3. Конкурент ждёт.
4. После коммита первого PostgreSQL на READ COMMITTED **перепроверяет условие WHERE** на новой версии строки. Этот механизм называется EvalPlanQual.
5. `status = 'FREE'` уже ложно → конкурент обновляет 0 строк.
6. Сервис видит 0 и бросает `SeatTakenException`.

Почему это хорошо: ни ретраев, ни долгих блокировок, один round-trip (один поход в БД). Обычно это лучший вариант для «занять ресурс».

**Что сказать на собесе / глубже**

`clearAutomatically` и ловушка без него:

- bulk-UPDATE идёт мимо persistence context;
- если сущность `Seat` уже загружена в этой транзакции, она останется со старым статусом FREE;
- дальнейшая логика (или dirty checking!) может вернуть старое значение;
- `clearAutomatically = true` очищает контекст после запроса, а `flushAutomatically = true` сбрасывает несохранённые изменения до него.

Ещё деталь: bulk-запрос не увеличивает `@Version` автоматически. Если смешиваете подходы, добавьте `s.version = s.version + 1`.

### 19. readOnly

**Коротко**

Верно: **A, C, D**.

- **A) Hibernate не выполняет dirty checking и не делает flush изменений** — да.
- **B) гарантирует, что метод не сможет изменить данные** — нет: это оптимизация и подсказка, а не механизм безопасности.
- **C) драйвер может пометить транзакцию как READ ONLY в БД, и UPDATE завершится ошибкой** — да.
- **D) позволяет маршрутизировать запросы на реплику** — да, при соответствующем DataSource.
- **E) отключает кэш первого уровня** — нет: кэш первого уровня есть всегда.

**На пальцах**

Это как табличка «только чтение» на папке. Она экономит работу (не нужно следить за правками) и подсказывает, куда направить запрос. Но если кто-то очень захочет, он может написать на другом листе.

**Как это работает**

1. Spring выставляет сессии Hibernate `FlushMode.MANUAL` и read-only по умолчанию. Снимки для dirty checking не делаются → меньше памяти и CPU.
2. Spring вызывает `Connection.setReadOnly(true)`. PgJDBC начинает транзакцию как `READ ONLY`, и запись падает с `cannot execute UPDATE in a read-only transaction`.
3. `AbstractRoutingDataSource` (+ `LazyConnectionDataSourceProxy`) может по флагу направлять запросы на реплику.

**Что сказать на собесе / глубже**

Почему B неверно: например, вложенный метод с REQUIRES_NEW спокойно пишет, и нативный запрос через другое соединение тоже. Так что `readOnly = true` — не гарантия.

### 20. Генерация id и батчинг

**Коротко**

При IDENTITY база сама выдаёт id во время вставки, поэтому Hibernate вынужден вставлять каждую строку сразу — и не может собрать вставки в пачку (батч). При SEQUENCE id берётся заранее, и вставки можно отправлять пачками.

**На пальцах**

Если номер выдают только на кассе после оплаты, чеки приходится пробивать по одному. Если номера выданы заранее пачкой, чеки можно подготовить и отправить все вместе.

**Как это работает**

- **IDENTITY** (`bigserial`/`generated as identity`):
    1. id известен только после INSERT;
    2. поэтому Hibernate вынужден выполнить INSERT **сразу** при `persist`;
    3. JDBC-батчинг вставок отключается.
- **SEQUENCE**:
    1. id берётся из последовательности до INSERT;
    2. вставки копятся до flush и уходят батчем.
    3. Pooled-оптимизатор: `allocationSize = 50` → один `nextval` на 50 id.
    4. Для этого последовательность должна иметь `INCREMENT BY 50`. Hibernate 6 по умолчанию создаёт `<entity>_seq` с шагом 50.
    5. Дырки в нумерации — нормально.

**Что сказать на собесе / глубже**

Настройки для батчинга:

- `spring.jpa.properties.hibernate.jdbc.batch_size=50`;
- `hibernate.order_inserts=true`, `hibernate.order_updates=true`;
- для PgJDBC — `reWriteBatchedInserts=true` (склеивает вставки в multi-row INSERT).

Для массовых загрузок быстрее всего — `COPY` или `JdbcTemplate.batchUpdate`.


### 21. Внешние вызовы в транзакции

**Коротко**

Внутри одной транзакции БД делаются вызов платёжного сервиса по HTTP и отправка в Kafka. Это плохо: транзакция держит блокировку и соединение слишком долго, а внешние системы не откатываются вместе с БД.

**На пальцах**

Вы заняли кассу и держите очередь, пока звоните в банк — до 30 секунд. Если после звонка что-то пошло не так, вы можете «отменить» свою запись в журнале, но деньги в банке уже списаны. Журнал и банк живут отдельно.

**Как это работает**

Проблемы:

1. HTTP-вызов до 30 с под `FOR UPDATE` → строка заказа заблокирована, соединение из пула занято всё это время. При 10 параллельных подтверждениях пул исчерпан, и сервис встаёт.
2. **Dual write** (запись в две разные системы): платёж прошёл, а транзакция откатилась (например, ошибка при коммите) → деньги списаны, статус не PAID. Или ретрай метода → **двойное списание**, потому что нет Idempotency-Key.
3. `kafkaTemplate.send` асинхронный и не участвует в транзакции БД:
    - сообщение может уйти, а транзакция откатиться → консьюмеры видят несуществующее подтверждение;
    - или коммит прошёл, а отправка не удалась → событие потеряно.
4. Таймауты транзакции и HTTP-клиента не согласованы. А если процесс упадёт между charge и commit, состояние будет неизвестно.

**Что сказать на собесе / глубже**

Архитектура получше — разбить на шаги со статусами (state machine, машина состояний):

1. T1 — `status = PAYMENT_PENDING` + запись в outbox.
2. Вне транзакции — вызов провайдера с `Idempotency-Key = orderId`.
3. T2 — по результату (или по webhook провайдера) `PAID/FAILED` + событие `OrderConfirmed` в **outbox** в той же транзакции.
4. Relay/Debezium публикует outbox в Kafka.
5. Плюс reconciliation-джоба для зависших `PAYMENT_PENDING`: она запрашивает статус у провайдера.

Это сага (блок 12).

### 22. «Вставить, если нет» через исключение

**Коротко**

При дубликате этот код не сработает как задумано. В PostgreSQL ошибка «ломает» всю транзакцию, а Spring помечает её «только откат». В итоге вместо тихого `return` будет ошибка при коммите.

**На пальцах**

Вы уронили краску на пол в комнате и решили просто выйти. Но комната уже испачкана: что бы вы ни делали дальше, убирать придётся всё. А охранник на выходе уже повесил табличку «отменить».

**Как это работает**

1. Дубликат → `saveAndFlush` падает с `DataIntegrityViolationException`.
2. В PostgreSQL ошибка внутри транзакции переводит её в состояние **aborted**.
3. Любые следующие команды получают `ERROR: current transaction is aborted, commands ignored until end of transaction block`.
4. Продолжить работу в этой транзакции нельзя: только откат (или savepoint, поставленный до вставки).

Со стороны Spring:

1. `saveAndFlush` — метод `@Transactional`-репозитория, присоединённый к нашей транзакции.
2. Исключение пролетело через его прокси → транзакция помечена **rollback-only**.
3. Наш `return` приведёт к `UnexpectedRollbackException` при коммите.
4. Плюс Hibernate-сессия после исключения считается в неконсистентном состоянии. Документация говорит: после исключения сессию нужно закрыть.

**Что сказать на собесе / глубже**

Правильно: `INSERT ... ON CONFLICT DO NOTHING` и проверка количества строк (задача 9) — вообще без исключений.

Если нужна именно логика через исключение:

- выполнять вставку в **отдельной** транзакции (REQUIRES_NEW в другом бине) и решать снаружи;
- но тогда вставка и бизнес-действие не атомарны — это хуже.

### 23. Оптимистическая или пессимистическая?

**Коротко**

Универсального ответа нет, всё зависит от нагрузки. В обычном режиме лучше атомарный условный UPDATE. На старте продаж главное — не пускать всех к одной строке. Последней защитой должно быть ограничение в самой БД.

**На пальцах**

Если за местом приходят по одному человеку в час, достаточно проверить и занять. Если в момент старта продаж прибежали 500 человек к одному месту, им нужна очередь или отдельная система записи, иначе будет давка. А надёжный замок на двери (ограничение в БД) нужен в любом случае.

**Как это работает**

**Обычный режим** (конкуренция за конкретное место низкая):

- **атомарный условный UPDATE** — проще и быстрее всего;
- `@Version` — если логика сложнее одного UPDATE: читаем, вычисляем, пишем.

**Старт продаж, 500 запросов на одно место:**

- оптимистика даст 499 неудачных попыток и ретраев, которые зря нагружают БД;
- пессимистика выстроит 500 транзакций в очередь на одной строке, и они будут держать 500 соединений;
- условный UPDATE: один выиграет, 499 быстро получат 0 строк → «место занято» — хорошо;
- ещё лучше — не пускать всех к одной строке:
    - ограничение скорости;
    - очередь (виртуальная «комната ожидания»);
    - временный hold места в Redis с TTL;
    - выдача мест из пула: `SELECT ... FOR UPDATE SKIP LOCKED LIMIT 1` — «любое свободное место в вагоне» (блок 6).

**4 места рядом одной операцией** — всё-или-ничего в одной транзакции:

- `UPDATE seat SET ... WHERE id IN (:ids) AND status='FREE'` и проверка, что обновлено ровно 4, иначе откат;
- или `SELECT ... WHERE id IN (...) ORDER BY id FOR UPDATE` (порядок против дедлоков).

**SERIALIZABLE:**

- корректно, в том числе для write skew;
- но любые конфликты дают ошибки `40001`, и **обязателен** ретрай всей транзакции;
- на горячих данных будет много откатов;
- предикатные блокировки (SIReadLock) расходуют память.

**Что сказать на собесе / глубже**

Какая ещё защита нужна, кроме кода: **уникальное ограничение** как последняя линия обороны.

- Например, `UNIQUE (train_id, seat_no, trip_date)` в таблице бронирований.
- Или частичный уникальный индекс `... WHERE status = 'BOOKED'`.
- Код может ошибиться, ограничение — нет.

### 24. equals/hashCode сущностей

**Коротко**

`@Data` сравнивает сущности по всем полям, а это ломается на ленивых связях и при изменении полей. Правильный equals для сущности опирается на стабильный идентификатор, а hashCode не должен меняться, пока объект лежит в `HashSet`.

**На пальцах**

`HashSet` раскладывает вещи по ящикам по «номеру» — hashCode. Если номер вещи изменился, пока она лежала в ящике, вы будете искать её в новом ящике и не найдёте, хотя она на месте.

**Как это работает**

Почему `@Data` от Lombok на сущности опасен — он генерирует equals/hashCode/toString по **всем** полям:

- обращение к lazy-коллекциям → `LazyInitializationException` или N+1;
- циклы в двунаправленных связях → `StackOverflowError` в `toString`/`hashCode`;
- изменение поля меняет hashCode → объект «теряется» в `HashSet`.

Что сломается с генерируемым id:

1. До `persist` id = null, после — конкретное значение.
2. Значит, hashCode **меняется** после сохранения.
3. Сущность, положенная в `HashSet` до persist, не находится после.
4. Это касается и `HashSet` в `@OneToMany`: добавленные до сохранения элементы потом «пропадают».

**Что сказать на собесе / глубже**

Рецепты:

1. Equals по id с проверкой `id != null` и **константный** hashCode (`getClass().hashCode()`). Корректно. Цена: все сущности класса лежат в одной корзине. Для коллекций связей это небольшие множества — приемлемо.
2. Бизнес-ключ (natural id: номер билета, UUID, сгенерированный в конструкторе) — лучший вариант.
3. Не переопределять вовсе, если сущности не кладутся в Set и не сравниваются между контекстами.

Учитывать Hibernate-прокси: сравнивать через `Hibernate.getClass(o)` и не использовать `getClass() !=` напрямую.

### 25. Связи и каскады

**Коротко**

Верно: **A, C, D**.

- **A) в двунаправленной `@OneToMany(mappedBy = "order")` владелец связи — сторона `@ManyToOne`** — да.
- **B) если добавить `item` только в `order.getItems()`, внешний ключ будет записан** — нет: изменения только в обратной стороне игнорируются, FK = null.
- **C) `orphanRemoval = true` удалит `OrderItem` из БД, если убрать его из коллекции** — да.
- **D) `@OneToMany` без `mappedBy` и без `@JoinColumn` создаёт промежуточную join-таблицу** — да.
- **E) `CascadeType.REMOVE` на `@ManyToOne` — хорошая практика** — нет: удаление позиции удалит весь заказ.

**На пальцах**

Владелец связи — та сторона, где физически лежит ссылка (внешний ключ). Если вы записали гостя только в список хозяина, а в анкете гостя хозяина не указали, база смотрит на анкету гостя — и связи там нет.

**Как это работает**

- B — неверно: владелец связи — `@ManyToOne` (`item.order`). Изменения только в обратной стороне (`mappedBy`) игнорируются при записи → FK = null. Поэтому пишут helper-методы: `order.addItem(item) { items.add(item); item.setOrder(this); }`.
- E — неверно: удаление одного `OrderItem` каскадно удалит `Order` (и с ним, через другие каскады, остальные позиции) — почти всегда ошибка. Каскады идут от родителя к детям в агрегате.
- D — подробнее: однонаправленный `@OneToMany` без `@JoinColumn` — это join-таблица и лишние операции. С `@JoinColumn` — лишние UPDATE для FK. Предпочтительна двунаправленная связь или однонаправленный `@ManyToOne`.

**Что сказать на собесе / глубже**

Полезное правило: всегда синхронизировать обе стороны двунаправленной связи через helper-методы и направлять каскады от родителя к детям.

### 26. Пайплайн обработки билетов

**Коротко**

Граница транзакции БД — одна: хранимая процедура, которая создаёт билет и пишет событие в outbox. S3 и Kafka в эту транзакцию не входят, поэтому повторы должны быть безопасными (идемпотентными): повторная загрузка в S3 кладёт тот же объект, а повторная обработка не создаёт второй билет.

**На пальцах**

Курьер принёс посылку. Сначала её кладут на склад (S3), потом записывают в журнал (БД). Если между этими шагами свет погас, посылка просто лежит на складе, и при повторной попытке её используют снова — ничего страшного, если класть её всегда на одну и ту же полку.

**Как это работает**

Разумная схема:

1. Получить сообщение (офсет не коммитится автоматически).
2. Загрузить оригинал в S3 по **детерминированному ключу**: `tickets/{source}/{externalId}/{sha256}.pdf` (или с `If-None-Match: *` — условная запись, блок 11). Повтор загрузки идемпотентен: тот же ключ, тот же объект.
3. **Одна транзакция БД:** хранимая процедура создаёт билет, сохраняет ссылку на S3-ключ и пишет событие в outbox. Коммит.
    - UNIQUE по `external_id` → повтор не создаёт дубль (`ON CONFLICT DO NOTHING` или проверка в процедуре).
4. Коммит офсета Kafka.

Что будет, если упасть между шагами:

- **После 2, до 3:** в S3 остаётся «сирота». Но при повторе (сообщение придёт снова) ключ тот же — объект просто будет использован.
    - Настоящие сироты (сообщение больше не придёт) чистятся lifecycle-правилом для префикса `staging/` или сверкой «объекты без записи в БД старше N часов».
    - Загрузку **не** делаем внутри транзакции БД: иначе соединение держится долго.
- **После 3, до 4:** сообщение придёт снова, процедура увидит существующий билет → no-op (ничего не делает, это идемпотентность). Outbox не задублируется, потому что вставка в него — в той же транзакции, что и билет.
- **После 4:** всё нормально.

**Что сказать на собесе / глубже**

- Relay публикует outbox в Kafka at-least-once → downstream-консьюмеры тоже должны быть идемпотентны по `eventId`.
- Это хороший момент рассказать о своём опыте в Firebird Tours: какие ключи идемпотентности использовали, как обрабатывали ошибки разбора (DLT), как мониторили лаг.

### 27. Миллион строк

**Коротко**

Обработать миллион строк через JPA в одной транзакции — плохая идея: кончится память, транзакция будет долго держать блокировки, а при ошибке в конце потеряется вся работа. Правильно — делать работу пачками, каждая в своей транзакции, или одним SQL.

**На пальцах**

Это как перенести миллион книг за один заход, держа все в руках. Удобнее возить тележками по тысяче и записывать, сколько уже перевезено, чтобы после перерыва продолжить с того же места.

**Как это работает**

Что будет через `findAll()` + изменение сущностей в одной транзакции:

- **память:** все 1 млн сущностей **и** их снимки лежат в persistence context → OOM;
- flush в конце — гигантский UPDATE-шторм;
- **блокировки:** транзакция держит блокировки на миллион строк минуты или часы → конкурирующие бронирования ждут;
- **WAL** (журнал изменений PostgreSQL) раздувается;
- долгая транзакция мешает VACUUM: она держит горизонт видимости → bloat (раздувание таблиц);
- откат при ошибке на 999 999-й строке теряет всё.

**Что сказать на собесе / глубже**

Как сделать правильно:

- Если логика выражается в SQL — **один или несколько bulk-UPDATE** порциями по диапазонам id: `UPDATE ticket SET price = price * 1.1 WHERE id BETWEEN :a AND :b`, с коммитом после каждой пачки.
- Если нужна Java-логика — chunk-обработка (Spring Batch или вручную):
    1. читать пачками по 1 000 через keyset-пагинацию: `WHERE id > :last ORDER BY id LIMIT 1000`, а не OFFSET;
    2. отдельная транзакция на пачку;
    3. `em.flush(); em.clear();` каждые `batch_size`;
    4. JDBC batching;
    5. либо `StatelessSession`/`JdbcTemplate.batchUpdate`.
- Идемпотентность и рестарт: хранить прогресс (последний id), чтобы продолжить после падения.

### 28. Изоляция в @Transactional

**Коротко**

`@Transactional(isolation = ...)` задаёт уровень изоляции только для **новой** транзакции. Если метод присоединяется к уже открытой транзакции, его уровень игнорируется. А на REPEATABLE READ и SERIALIZABLE в PostgreSQL код должен уметь повторять транзакцию при конфликте.

**На пальцах**

Уровень изоляции — это правила комнаты, в которой идёт сделка. Их устанавливает тот, кто открыл комнату. Если вы вошли в уже открытую комнату, ваши правила ничего не меняют — действуют правила хозяина.

**Как это работает**

1. `JpaTransactionManager` с `HibernateJpaDialect` при старте **новой** транзакции выставляет `Connection.setTransactionIsolation(...)`.
2. По завершении он возвращает прежний уровень.
3. Для участвующей (присоединяющейся) транзакции уровень **игнорируется** — действует уровень внешней.
4. Если у менеджера включено `validateExistingTransaction=true`, при несовпадении уровней будет исключение.

**Что сказать на собесе / глубже**

Что нужно сделать в коде при REPEATABLE READ/SERIALIZABLE в PostgreSQL:

- конфликты дают `40001 serialization_failure` (а SERIALIZABLE — ещё и при read-only аномалиях);
- поэтому код **обязан** повторять транзакцию целиком;
- Spring транслирует эту ошибку в `CannotAcquireLockException`/`ConcurrencyFailureException` → ретрай снаружи транзакции, как в задаче 16;
- на этих уровнях снимок берётся на первом запросе и держится до конца → длинные транзакции растят bloat.

