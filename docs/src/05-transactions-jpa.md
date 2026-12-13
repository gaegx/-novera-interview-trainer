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

## Уровень 1 — база

### 1. [Открытый] Что делает @Transactional на самом деле
Опишите путь вызова `orderService.place(...)` с `@Transactional` от контроллера до коммита: кто открывает транзакцию, где хранится соединение, как репозиторий «узнаёт», что он внутри транзакции, когда происходит commit/rollback.

### 2. [Код] Checked-исключение (слабое место)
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
При каких исключениях, вылетевших из `@Transactional`-метода (без `rollbackFor`), транзакция **откатится**?
- A) `IllegalStateException`
- B) `java.io.IOException`
- C) `java.sql.SQLException`
- D) `org.springframework.dao.DataIntegrityViolationException`
- E) `OutOfMemoryError`
- F) исключение, которое было поймано внутри метода и не проброшено

### 4. [Код] Self-invocation и REQUIRES_NEW (слабое место)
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
Опишите REQUIRED, REQUIRES_NEW, NESTED, SUPPORTS, NOT_SUPPORTED, MANDATORY, NEVER. Чем физически REQUIRES_NEW отличается от NESTED? Какой скрытый риск у REQUIRES_NEW при маленьком пуле соединений?

### 6. [Код] Dirty checking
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
Какие ассоциации по умолчанию EAGER в JPA?
- A) `@ManyToOne` B) `@OneToMany` C) `@OneToOne` D) `@ManyToMany` E) `@ElementCollection`

## Уровень 2 — middle

### 8. [Код] UnexpectedRollbackException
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
Когда возникает `LazyInitializationException`? Что делает `spring.jpa.open-in-view=true` (значение по умолчанию!) и почему его рекомендуют выключать?

### 14. [Код] save() с заданным id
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
Добавьте в `Seat` оптимистическую блокировку. Какой SQL сгенерирует Hibernate при обновлении? Какое исключение получит проигравшая транзакция? Напишите retry так, чтобы он **работал** (где граница транзакции, где ретрай).

### 17. [Код] Пессимистическая блокировка
Напишите метод репозитория с `@Lock(LockModeType.PESSIMISTIC_WRITE)`. Какой SQL уйдёт в PostgreSQL? Что делает вторая транзакция? Как не ждать бесконечно? Какие риски у этого подхода?

### 18. [Код] Атомарный условный UPDATE
Реализуйте бронирование одним SQL-запросом через Spring Data. Почему это решает гонку без явных блокировок? Что такое `clearAutomatically` и какая ловушка без него?

### 19. [Тест] readOnly = true
Что делает `@Transactional(readOnly = true)` с Hibernate и PostgreSQL?
- A) Hibernate не выполняет dirty checking и не делает flush изменений.
- B) Гарантирует, что метод не сможет изменить данные ни при каких условиях.
- C) Драйвер может пометить транзакцию как READ ONLY в БД; тогда UPDATE завершится ошибкой.
- D) Позволяет маршрутизировать запросы на реплику (при соответствующем DataSource).
- E) Отключает кэш первого уровня.

### 20. [Открытый] Генерация id и batch insert
IDENTITY vs SEQUENCE в Hibernate. Почему с IDENTITY не работает JDBC-батчинг вставок? Что такое `allocationSize` и pooled-оптимизатор? Какие настройки нужны для батчинга?

## Уровень 3 — глубина

### 21. [Баг] Внешние вызовы внутри транзакции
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
«Что выберете для бронирования мест?» → «А в момент старта продаж популярного поезда, когда на одно место 500 запросов?» → «А если нужно забронировать 4 места рядом одной операцией?» → «А SERIALIZABLE?» → «Какая ещё защита нужна, кроме кода?»

### 24. [Открытый] equals/hashCode у сущностей
Почему `@Data` от Lombok на сущности опасен? Как правильно писать equals/hashCode для сущности с генерируемым id? Что сломается в `HashSet` в `@OneToMany`?

### 25. [Тест] Связи и каскады
Какие утверждения верны?
- A) В двунаправленной связи `@OneToMany(mappedBy = "order")` владелец связи — сторона `@ManyToOne`.
- B) Если добавить `item` только в `order.getItems()`, не установив `item.setOrder(order)`, внешний ключ будет записан.
- C) `orphanRemoval = true` удалит `OrderItem` из БД, если убрать его из коллекции.
- D) `@OneToMany` без `mappedBy` и без `@JoinColumn` создаёт промежуточную join-таблицу.
- E) `CascadeType.REMOVE` на `@ManyToOne` — хорошая практика.

### 26. [Дизайн] Границы транзакций в пайплайне обработки билетов
Пайплайн (как в Firebird Tours): сообщение из Kafka → разбор → загрузка оригинала в S3 → вызов хранимой процедуры, которая создаёт билет и пишет событие в outbox → коммит офсета. Где границы транзакций? Что будет, если упасть между каждой парой шагов? Как избежать «осиротевших» объектов в S3 и двойных билетов?

### 27. [Дожим] Миллион строк в одной транзакции
«Нужно пересчитать цену у 1 000 000 билетов через JPA» → «Что будет с памятью?» → «А с блокировками и WAL?» → «Как сделать правильно?»

### 28. [Открытый] Уровень изоляции через @Transactional
Как работает `@Transactional(isolation = Isolation.REPEATABLE_READ)` с JPA? Что случится, если внутренний метод с другим уровнем изоляции присоединяется к внешней транзакции? Что нужно сделать в коде при использовании REPEATABLE READ/SERIALIZABLE в PostgreSQL?

---

## Ответы и разбор {: .answers}

### 1. Механизм @Transactional
Контроллер вызывает **прокси** (CGLIB-подкласс) → `TransactionInterceptor` читает атрибуты (`TransactionAttributeSource`) → `PlatformTransactionManager.getTransaction()` (`JpaTransactionManager`): создаёт `EntityManager`, берёт JDBC-соединение из пула (HikariCP), делает `setAutoCommit(false)` → **привязывает** EntityManager/соединение к текущему потоку через `TransactionSynchronizationManager` (`ThreadLocal`-карты ресурсов) → вызывает реальный метод. Репозитории получают shared EntityManager-прокси, который ищет EntityManager текущей транзакции в этом `ThreadLocal`. После метода: нормальный выход → `commit` (flush persistence context → SQL → `COMMIT`); исключение → проверка rollback rules → `rollback` или `commit`. Затем ресурсы отвязываются, соединение возвращается в пул.
Следствия: транзакция привязана к **потоку** (не переходит в `@Async`/`CompletableFuture`); работает только при вызове через прокси.

### 2. Checked-исключение
В БД будет **PAID**. По умолчанию Spring откатывает только на `RuntimeException` и `Error`; checked-исключение → **commit** (исторически — как в EJB: checked = «бизнес-исход»). Dirty checking при коммите запишет `status = PAID`, хотя денег нет.
Исправления:
1. `@Transactional(rollbackFor = Exception.class)` (или конкретный класс).
2. Сделать исключение unchecked (`extends RuntimeException`) — современный стиль.
3. Spring 6.2+: глобально `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)` — документация прямо рекомендует, особенно для Kotlin.
4. Исправить логику: менять статус только **после** успешного списания; а внешний вызов вообще вынести из транзакции (задача 21).
**Сильный ответ** объясняет не только «как починить», но и почему так задумано и что `rollbackFor` наследуется подклассами исключения.

### 3. Правила отката
Откатят: **A, D, E**. B, C — checked (`SQLException` тоже checked!) → commit. D — `DataAccessException` — runtime-иерархия Spring, в неё транслируются ошибки JDBC/JPA. F — интерцептор не видит пойманное исключение → commit (если только кто-то внутри не пометил транзакцию rollback-only, см. задачу 8).

### 4. Self-invocation и REQUIRES_NEW
Записи **не будет**. `logFailure` вызывается через `this` → мимо прокси → `REQUIRES_NEW` игнорируется, метод выполняется в **той же** транзакции, что и `process`. Затем `throw e` → откат всей транзакции, включая вставку в `processing_failure`.
Исправление: вынести `logFailure` в отдельный бин (`FailureLogger`) и вызывать через него → прокси приостановит внешнюю транзакцию и откроет новую на **другом соединении**, она закоммитится независимо. Альтернативы (хуже): self-injection, `TransactionTemplate` с `PROPAGATION_REQUIRES_NEW` программно (явно и прозрачно — тоже хороший вариант).
Обратите внимание на дополнительную тонкость: внутри REQUIRES_NEW нельзя использовать сущности из внешней транзакции как managed — это другой persistence context.

### 5. Propagation
| Тип | Есть внешняя транзакция | Нет внешней |
|---|---|---|
| REQUIRED (по умолч.) | присоединиться | создать |
| REQUIRES_NEW | приостановить внешнюю, создать новую | создать |
| NESTED | savepoint внутри внешней | создать |
| SUPPORTS | присоединиться | без транзакции |
| NOT_SUPPORTED | приостановить, выполнить без транзакции | без транзакции |
| MANDATORY | присоединиться | исключение |
| NEVER | исключение | без транзакции |

REQUIRES_NEW — **отдельная физическая транзакция и отдельное соединение**; её коммит не зависит от внешней (и наоборот). NESTED — то же соединение, `SAVEPOINT`; откат вложенной — `ROLLBACK TO SAVEPOINT`, но коммит происходит только вместе с внешней. NESTED полноценно работает с `DataSourceTransactionManager`/JDBC; с JPA откат к savepoint не откатывает состояние persistence context — использовать осторожно.
Риск REQUIRES_NEW: каждая внешняя транзакция держит соединение и просит **второе**. Пул 10, пришло 10 параллельных запросов → все 10 соединений заняты внешними транзакциями, все ждут второе → **deadlock пула** до `connectionTimeout` (30 с в Hikari). Решение: размер пула с запасом, или не вкладывать REQUIRES_NEW в горячих путях.

### 6. Dirty checking
(1) — **да**: `r` в состоянии managed, при flush перед коммитом Hibernate сравнивает текущее состояние со снимком (snapshot), сделанным при загрузке, и генерирует UPDATE. `save()` для managed-сущности не нужен (вызов — no-op с точки зрения SQL).
(2) — **нет**: `findById` выполняется в собственной короткой транзакции репозитория, после неё persistence context закрыт, сущность detached — изменения никуда не уходят. (С `open-in-view=true` EntityManager жив до конца запроса, но транзакции нет → flush тоже не произойдёт.)
Состояния: **transient** (new, не связана с контекстом), **managed** (в persistence context, изменения отслеживаются), **detached** (была managed, контекст закрыт/`detach`/`clear`), **removed** (помечена на удаление при flush).

### 7. FetchType
EAGER: **A и C** (`*ToOne`). Остальные — LAZY. Практика: явно ставить `fetch = FetchType.LAZY` на `@ManyToOne`/`@OneToOne`, а нужные связи подгружать запросом (`JOIN FETCH`, `@EntityGraph`). EAGER нельзя «выключить» в конкретном запросе, и он легко порождает N+1 на JPQL-запросах.

### 8. UnexpectedRollbackException
Заказ **не сохранится**, а вызывающий получит **`UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`**.
Механизм: `addBonus` с REQUIRED **присоединился** к транзакции `placeOrder`. Исключение пролетело через его прокси → `TransactionInterceptor` решил откатить, но транзакция не его (participating) → он может лишь пометить общую транзакцию **rollback-only** (`globalRollbackOnParticipationFailure = true`). Мы поймали исключение — но флаг уже стоит. При попытке коммита в `placeOrder` менеджер видит флаг, откатывает всё и бросает `UnexpectedRollbackException`, чтобы вы не думали, что закоммитилось.
Варианты:
- Бонус — независимое действие → `addBonus` с `REQUIRES_NEW` (его сбой не трогает заказ) или асинхронно после коммита (событие/outbox).
- Бонус не должен падать → `noRollbackFor = BonusLimitException.class` на `addBonus` (и обязательно продумать, что в его частичных изменениях).
- Проверять условие до вызова, а не управлять потоком через исключения.
Та же ловушка — с методами Spring Data (`SimpleJpaRepository` сам `@Transactional`): поймали исключение из `saveAndFlush` — транзакция уже rollback-only (задача 22).

### 9. Идемпотентный консьюмер
Это классический **check-then-act**: проверка `existsById` и вставка — две отдельные операции, между ними нет блокировки. На READ COMMITTED две транзакции с одинаковым `eventId` (дубль от продюсера, повторная доставка после ребаланса, ретрай после таймаута коммита офсета, два инстанса во время перехода партиции) обе выполнят `SELECT` → «не найдено» → обе зачислят деньги → обе сделают `INSERT`. Если на `event_id` есть PK/UNIQUE, вторая вставка упадёт **при коммите/flush** — но если `credit` — это отдельная транзакция или внешний вызов, деньги уже ушли; если всё в одной транзакции, вторая откатится целиком (уже лучше, но это «защита по счастливой случайности», и консьюмер получит ошибку → ретраи → DLT).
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
Конкурентный дубль на `INSERT ... ON CONFLICT` **ждёт** коммита первой транзакции (уникальный индекс): если первая закоммитилась → 0 строк, если откатилась → вставит и обработает. Источник истины — уникальное ограничение в БД, а не `if` в Java.
Альтернатива — естественная идемпотентность операции: `UPDATE account SET balance = balance + :a WHERE ...` плюс уникальный ключ операции в таблице проводок (`UNIQUE(payment_id)`).
Ключ партиции: сообщения с одним ключом идут в одну партицию → в одной consumer group в каждый момент их обрабатывает один поток **последовательно** — это снижает вероятность параллельной обработки дублей, но **не** устраняет дубли: at-least-once доставка повторит сообщение после сбоя до коммита офсета, а во время ребаланса старый владелец партиции может ещё дорабатывать батч, когда новый уже начал. Ключ → порядок, уникальное ограничение → идемпотентность.

### 10. Persistence context
Один SELECT: второй `find` возвращает объект из кэша первого уровня (identity map: одна строка = один объект в пределах контекста) → `true`. Затем `1`: перед выполнением JPQL-запроса с FlushMode.AUTO Hibernate делает **flush** изменённых сущностей, если запрос затрагивает их таблицы, — чтобы запрос видел изменения своей же транзакции. UPDATE уйдёт в БД до SELECT (но не закоммитится). Кэш первого уровня работает только для `find`/`getReference` по id; JPQL всегда идёт в БД (результаты затем «склеиваются» с уже управляемыми объектами — значения из БД **не** перезаписывают managed-сущности).

### 11. N+1
**101 запрос**: 1 на заказы + по одному на `items` каждого заказа при первом обращении к ленивой коллекции.
Исправления:
1. `@Query("select distinct o from Order o left join fetch o.items")` — один запрос; минус: декартово произведение строк, проблемы с пагинацией (задача 12). (В Hibernate 6 дубли корневых сущностей удаляются автоматически, `distinct` не обязателен.)
2. `@EntityGraph(attributePaths = "items")` на методе репозитория — то же, декларативно.
3. `@BatchSize(size = 50)` на коллекции или глобально `hibernate.default_batch_fetch_size=50` → `where order_id in (?, ?, ...)` — 1 + ⌈100/50⌉ = 3 запроса, дружит с пагинацией. Хороший глобальный дефолт.
4. **DTO-проекция**: `select new com.x.OrderDto(o.id, count(i)) from Order o left join o.items i group by o.id` — самое эффективное для чтения (никаких сущностей и dirty checking).
Обнаружение: логирование SQL в тестах + счётчик запросов (`hibernate.generate_statistics`, `datasource-proxy`, библиотеки вроде `db-util`/`Hypersistence Utils` с assert на число запросов), в проде — APM/трейсинг (много одинаковых коротких SELECT в одном span).

### 12. JOIN FETCH и пагинация
Ответ: **B**. При fetch-join коллекции SQL `LIMIT` резал бы строки join'а, а не заказы, поэтому Hibernate выбирает все строки и пагинирует в памяти с предупреждением `HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory` (можно сделать ошибкой: `hibernate.query.fail_on_pagination_over_collection_fetch=true`). На больших таблицах — OOM. Кроме того, для `Page` нужен count-запрос (`countQuery` без fetch). Правильно — **двухшаговый** подход: (1) страница id `select o.id from Order o where ... order by ...` с пагинацией, (2) `select o from Order o join fetch o.items where o.id in :ids`. Либо `@BatchSize`.
Два `List` в fetch → **`MultipleBagFetchException: cannot simultaneously fetch multiple bags`** (bag = неупорядоченная коллекция с дублями; декартово произведение не разобрать). Не лечите заменой на `Set` бездумно — получите декартово произведение N×M строк. Правильно: один fetch за запрос, вторую коллекцию — отдельным запросом или batch fetching.

### 13. LazyInitializationException и OSIV
Возникает при обращении к неинициализированному lazy-прокси/коллекции, когда сессия (persistence context) уже закрыта — типично в контроллере/сериализаторе Jackson после выхода из `@Transactional`-сервиса.
OSIV (`OpenEntityManagerInViewInterceptor`) держит EntityManager открытым до конца HTTP-запроса → lazy-загрузка работает в контроллере и при сериализации. Почему выключать:
- соединение с БД может удерживаться на всё время запроса (включая рендер и медленные внешние вызовы) → исчерпание пула под нагрузкой;
- скрытые N+1 запросы в слое представления, вне транзакции (каждый — в autocommit);
- размытая ответственность: что загружается, решает Jackson.
Spring Boot по умолчанию включает OSIV и пишет предупреждение при старте. Правильно: `open-in-view=false`, явные fetch-планы и DTO на выходе из сервиса.

### 14. save() с заданным id
SQL: `SELECT` по id (merge проверяет существование) → `INSERT ... price = 10.00` при коммите. В БД **10.00**, а не 12.00.
Механизм: `SimpleJpaRepository.save` вызывает `em.persist`, если `isNew(entity)`, иначе `em.merge`. `isNew` по умолчанию: id == null (для примитива — 0) или, если есть `@Version` обёрточного типа, version == null. Здесь id задан, версии нет → **merge**. `merge` копирует состояние в **другой** managed-экземпляр и возвращает его; `t` остаётся не управляемым → `setPrice(12)` никто не отслеживает.
Исправления: использовать результат (`t = ticketRepo.save(t)`); реализовать `Persistable<String>` с флагом `isNew` (`@Transient boolean isNew = true`, сбрасывается в `@PostPersist/@PostLoad`) → persist без лишнего SELECT; добавить `@Version Long version` (null → новый); генерируемый id.

### 15. Бронирование: аномалия
Шаги на READ COMMITTED (T1 — заказ 1, T2 — заказ 2):
1. T1: `SELECT * FROM seat WHERE id=7` → FREE.
2. T2: `SELECT * FROM seat WHERE id=7` → FREE (T1 ещё ничего не записал).
3. T1: flush → `UPDATE seat SET status='BOOKED', order_id=1 WHERE id=7` → строка заблокирована T1. COMMIT.
4. T2: `UPDATE seat SET status='BOOKED', order_id=2 WHERE id=7` — ждала блокировку T1, после коммита T1 перечитывает строку, условие `WHERE id=7` по-прежнему истинно → обновляет. COMMIT.
Итог: `order_id = 2`, но **оба** клиента получили «успешно забронировано», первый — с местом, которого у него нет.
Аномалия — **lost update** (потерянное обновление): обе транзакции прочитали одно значение и записали изменения, основанные на нём; запись T1 затёрта T2. Это **не** non-repeatable read: тот подразумевает, что *одна* транзакция дважды читает строку и видит разные значения; здесь каждая читает один раз. Не dirty read (в PostgreSQL его нет вообще). Write skew — когда транзакции читают пересекающееся множество, а пишут **разные** строки (например, «в вагоне не больше 2 мест на один заказ» по count → каждая вставляет свою строку).
Исправления (подробно — задачи 16–18):
1. **Пессимистическая блокировка:** `SELECT ... FOR UPDATE` (`@Lock(PESSIMISTIC_WRITE)`) → T2 ждёт и после коммита T1 видит BOOKED.
2. **Оптимистическая:** `@Version` → `UPDATE ... WHERE id=7 AND version=3` у T2 обновит 0 строк → `OptimisticLockException` → retry → увидит BOOKED → `SeatTakenException`.
3. **Атомарный условный UPDATE:** `UPDATE seat SET status='BOOKED', order_id=:o WHERE id=:id AND status='FREE'` → у T2 0 строк (после ожидания блокировки PostgreSQL **перепроверяет** WHERE по новой версии строки).
4. **REPEATABLE READ / SERIALIZABLE + retry:** T2 получит `ERROR: could not serialize access due to concurrent update` (SQLSTATE 40001) → повтор всей транзакции.

### 16. @Version + retry
```java
@Entity
class Seat {
    @Id Long id;
    @Enumerated(EnumType.STRING) SeatStatus status;
    Long orderId;
    @Version Long version;
}
```
SQL при flush: `UPDATE seat SET status=?, order_id=?, version=4 WHERE id=? AND version=3`. Если обновлено 0 строк → Hibernate бросает `OptimisticLockException` (`StaleObjectStateException`), Spring транслирует в **`ObjectOptimisticLockingFailureException`** (подкласс `OptimisticLockingFailureException`). Обычно это происходит **при коммите**, т.е. уже после выхода из вашего метода — ловить внутри метода бесполезно.
Retry должен быть **снаружи** транзакции — каждая попытка с новым persistence context и свежим чтением:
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
(`@EnableRetry`; или цикл с `TransactionTemplate`.) Ретрай внутри того же `@Transactional` не работает: транзакция уже rollback-only, а persistence context содержит устаревшую сущность. При повторе сервис прочитает BOOKED и бросит `SeatTakenException` — бизнес-ответ «место занято».
Компромисс: нет ожидания блокировок, хорошо при **низкой** конкуренции; при высокой — лавина ретраев.

### 17. Пессимистическая блокировка
```java
public interface SeatRepository extends JpaRepository<Seat, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "0")) // NOWAIT, опционально
    @Query("select s from Seat s where s.id = :id")
    Optional<Seat> findByIdForUpdate(@Param("id") Long id);
}
```
SQL: `select ... from seat s where s.id=? for update` (с hint 0 → `for update nowait`; значение `-2` в Hibernate → `skip locked`). `PESSIMISTIC_READ` → `for share`. Метод должен вызываться в транзакции (иначе `TransactionRequiredException`). T2 **ждёт** на своём SELECT, пока T1 не завершится, потом читает уже BOOKED. Как не ждать вечно: `NOWAIT` (сразу ошибка `55P03 lock_not_available`), `SET LOCAL lock_timeout = '3s'` в транзакции или глобальный `lock_timeout` для роли, плюс `@Transactional(timeout = ...)`.
Риски: удержание блокировок во время долгой работы (нельзя делать внешние вызовы под `FOR UPDATE`), дедлоки при блокировке нескольких строк в разном порядке (блокируйте в порядке id: `where id in (...) order by id for update`), снижение пропускной способности на «горячих» строках, исчерпание пула соединений ожидающими.

### 18. Атомарный условный UPDATE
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
Почему работает: проверка и запись — **одна** операция в БД. UPDATE берёт блокировку строки; конкурент ждёт, а после коммита первого PostgreSQL на READ COMMITTED **перепроверяет условие WHERE** на новой версии строки (EvalPlanQual) → `status = 'FREE'` уже ложно → 0 строк. Ни ретраев, ни долгих блокировок, один round-trip — обычно лучший вариант для «занять ресурс».
`clearAutomatically`: bulk-UPDATE идёт мимо persistence context; если сущность `Seat` уже загружена в этой транзакции, она останется со старым статусом FREE → дальнейшая логика (или dirty checking!) может вернуть старое значение. `clearAutomatically = true` очищает контекст после запроса, `flushAutomatically = true` сбрасывает несохранённые изменения до него. Также bulk-запрос не увеличивает `@Version` автоматически — добавьте `s.version = s.version + 1`, если смешиваете подходы.

### 19. readOnly
Верно: **A, C, D**. Spring выставляет сессии Hibernate `FlushMode.MANUAL` и read-only по умолчанию (не делаются снимки для dirty checking → меньше памяти и CPU); вызывает `Connection.setReadOnly(true)` — PgJDBC начинает транзакцию как `READ ONLY`, и запись падает `cannot execute UPDATE in a read-only transaction`; `AbstractRoutingDataSource` (+ `LazyConnectionDataSourceProxy`) может по флагу направлять на реплику. B — неверно: это оптимизация и подсказка, а не механизм безопасности (например, вложенный REQUIRES_NEW-метод пишет спокойно; натив через другое соединение тоже). E — неверно: кэш первого уровня есть всегда.

### 20. Генерация id и батчинг
- **IDENTITY** (`bigserial`/`generated as identity`): id известен только после INSERT → Hibernate вынужден выполнить INSERT **сразу** при `persist` → JDBC-батчинг вставок отключается.
- **SEQUENCE**: id берётся из последовательности до INSERT → вставки копятся до flush и уходят батчем. Pooled-оптимизатор: `allocationSize = 50` → один `nextval` на 50 id (последовательность должна иметь `INCREMENT BY 50`; Hibernate 6 по умолчанию создаёт `<entity>_seq` с шагом 50). Дырки в нумерации — нормально.
- Настройки: `spring.jpa.properties.hibernate.jdbc.batch_size=50`, `hibernate.order_inserts=true`, `hibernate.order_updates=true`; для PgJDBC — `reWriteBatchedInserts=true` (склеивает в multi-row INSERT). Для массовых загрузок быстрее всего — `COPY` или `JdbcTemplate.batchUpdate`.

### 21. Внешние вызовы в транзакции
Проблемы:
1. HTTP-вызов до 30 с под `FOR UPDATE` → строка заказа заблокирована, соединение из пула занято всё это время → при 10 параллельных подтверждениях пул исчерпан, сервис встаёт.
2. **Dual write:** платёж прошёл, а транзакция откатилась (например, ошибка при коммите) → деньги списаны, статус не PAID. Или ретрай метода → **двойное списание** (нет Idempotency-Key).
3. `kafkaTemplate.send` асинхронный и не участвует в транзакции БД: сообщение может уйти, а транзакция откатиться (консьюмеры видят несуществующее подтверждение), или коммит прошёл, а отправка не удалась → событие потеряно.
4. Таймаут транзакции/HTTP-клиента не согласованы; при падении процесса между charge и commit — неизвестное состояние.
Архитектура: разбить на шаги со статусами (state machine): T1 — `status = PAYMENT_PENDING` + запись в outbox; вне транзакции — вызов провайдера с `Idempotency-Key = orderId`; T2 — по результату (или по webhook провайдера) `PAID/FAILED` + событие `OrderConfirmed` в **outbox** в той же транзакции; relay/Debezium публикует в Kafka. Плюс reconciliation-джоба для зависших `PAYMENT_PENDING` (запрос статуса у провайдера). Это сага (блок 12).

### 22. «Вставить, если нет» через исключение
В PostgreSQL ошибка внутри транзакции переводит её в состояние **aborted**: любые следующие команды получают `ERROR: current transaction is aborted, commands ignored until end of transaction block` — продолжить работу в этой транзакции нельзя (только откат; или savepoint до вставки). Со стороны Spring: `saveAndFlush` — метод `@Transactional`-репозитория, присоединённый к нашей транзакции; исключение пролетело через его прокси → транзакция помечена **rollback-only** → наш `return` приведёт к `UnexpectedRollbackException` при коммите. Плюс Hibernate-сессия после исключения считается в неконсистентном состоянии (документация: после исключения сессию нужно закрыть).
Правильно: `INSERT ... ON CONFLICT DO NOTHING` и проверка количества строк (задача 9) — без исключений вообще. Если нужна именно логика через исключение — выполнять вставку в **отдельной** транзакции (REQUIRES_NEW в другом бине) и решать снаружи, но тогда вставка и бизнес-действие не атомарны — хуже.

### 23. Оптимистическая или пессимистическая?
- Обычный режим (конкуренция за конкретное место низкая): **атомарный условный UPDATE** — проще и быстрее всего; `@Version` — если логика сложнее одного UPDATE (читаем, вычисляем, пишем).
- Старт продаж, 500 запросов на одно место: оптимистика даст 499 неудачных попыток и ретраев (зря нагружают БД); пессимистика выстроит 500 транзакций в очередь на одной строке, держа 500 соединений. Условный UPDATE: один выиграет, 499 быстро получат 0 строк → «место занято» — хорошо. Ещё лучше — не пускать всех к одной строке: ограничение скорости, очередь (виртуальная «комната ожидания»), временный hold места в Redis с TTL, выдача мест из пула (`SELECT ... FOR UPDATE SKIP LOCKED LIMIT 1` — «любое свободное место в вагоне», блок 6).
- 4 места рядом: всё-или-ничего в одной транзакции: `UPDATE seat SET ... WHERE id IN (:ids) AND status='FREE'` и проверка, что обновлено ровно 4, иначе откат; или `SELECT ... WHERE id IN (...) ORDER BY id FOR UPDATE` (порядок против дедлоков).
- SERIALIZABLE: корректно и для write skew, но любые конфликты → ошибки `40001`, **обязателен** ретрай всей транзакции; на горячих данных много откатов; предикатные блокировки (SIReadLock) расходуют память.
- Помимо кода: **уникальное ограничение** как последняя линия обороны — например, `UNIQUE (train_id, seat_no, trip_date)` в таблице бронирований или частичный уникальный индекс `... WHERE status = 'BOOKED'`. Код может ошибиться, ограничение — нет.

### 24. equals/hashCode сущностей
`@Data` генерирует equals/hashCode/toString по **всем** полям: обращение к lazy-коллекциям → `LazyInitializationException` или N+1; циклы в двунаправленных связях → `StackOverflowError` в `toString`/`hashCode`; изменение поля меняет hashCode → объект «теряется» в `HashSet`.
С генерируемым id: до `persist` id = null, после — значение → hashCode **меняется** после сохранения → сущность, положенная в `HashSet` до persist, не находится после. Рецепты: (1) equals по id с проверкой `id != null` и **константный** hashCode (`getClass().hashCode()`) — корректно, цена — все сущности класса в одной корзине (для коллекций связей это небольшие множества — приемлемо); (2) бизнес-ключ (natural id: номер билета, UUID, сгенерированный в конструкторе) — лучший вариант; (3) не переопределять вовсе, если сущности не кладутся в Set/не сравниваются между контекстами. Учитывать Hibernate-прокси: сравнивать через `Hibernate.getClass(o)` / не использовать `getClass() !=` напрямую.

### 25. Связи и каскады
Верно: **A, C, D**.
- B — неверно: владелец связи — `@ManyToOne` (`item.order`); изменения только в обратной стороне (`mappedBy`) игнорируются при записи → FK = null. Поэтому пишут helper-методы `order.addItem(item) { items.add(item); item.setOrder(this); }`.
- E — неверно: удаление одного `OrderItem` каскадно удалит `Order` (и с ним, через другие каскады, остальные позиции) — почти всегда ошибка. Каскады — от родителя к детям в агрегате.
- D — однонаправленный `@OneToMany` без `@JoinColumn` — join-таблица и лишние операции; с `@JoinColumn` — лишние UPDATE для FK. Предпочтительна двунаправленная связь или однонаправленный `@ManyToOne`.

### 26. Пайплайн обработки билетов
Разумная схема:
1. Получить сообщение (офсет не коммитится автоматически).
2. Загрузить оригинал в S3 по **детерминированному ключу**: `tickets/{source}/{externalId}/{sha256}.pdf` (или с `If-None-Match: *` — условная запись, блок 11). Повтор загрузки идемпотентен — тот же ключ, тот же объект.
3. **Одна транзакция БД:** хранимая процедура создаёт билет (UNIQUE по `external_id` → повтор не создаёт дубль, `ON CONFLICT DO NOTHING`/проверка в процедуре), сохраняет ссылку на S3-ключ и пишет событие в outbox. Коммит.
4. Коммит офсета Kafka.
Сбои: после 2 до 3 → в S3 «сирота», но при повторе (сообщение придёт снова) ключ тот же — объект просто будет использован; настоящие сироты (сообщение больше не придёт) чистятся lifecycle-правилом для префикса `staging/` или сверкой «объекты без записи в БД старше N часов». Загрузку **не** делаем внутри транзакции БД (долго держать соединение). После 3 до 4 → сообщение придёт снова, процедура увидит существующий билет → no-op (идемпотентность), outbox не задублируется, т.к. вставка в него — в той же транзакции, что и билет. После 4 — норма. Relay публикует outbox в Kafka at-least-once → downstream-консьюмеры тоже идемпотентны по `eventId`.
Это хороший момент рассказать о своём опыте в Firebird Tours: какие ключи идемпотентности использовали, как обрабатывали ошибки разбора (DLT), как мониторили лаг.

### 27. Миллион строк
Через `findAll()` + изменение сущностей в одной транзакции: все 1 млн сущностей **и** их снимки в persistence context → OOM; flush в конце — гигантский UPDATE-шторм; транзакция держит блокировки на миллион строк минуты/часы (конкурирующие бронирования ждут), раздувает WAL, мешает VACUUM (долгая транзакция держит горизонт видимости → bloat), откат при ошибке на 999 999-й строке теряет всё.
Правильно:
- Если логика выражается в SQL — **один или несколько bulk-UPDATE** порциями по диапазонам id: `UPDATE ticket SET price = price * 1.1 WHERE id BETWEEN :a AND :b` с коммитом после каждой пачки.
- Если нужна Java-логика — chunk-обработка (Spring Batch или вручную): читать пачками по 1 000 (keyset-пагинация `WHERE id > :last ORDER BY id LIMIT 1000`, не OFFSET), отдельная транзакция на пачку, `em.flush(); em.clear();` каждые `batch_size`, JDBC batching; либо `StatelessSession`/`JdbcTemplate.batchUpdate`.
- Идемпотентность и рестарт: хранить прогресс (последний id), чтобы продолжить после падения.

### 28. Изоляция в @Transactional
`JpaTransactionManager` с `HibernateJpaDialect` при старте **новой** транзакции выставляет `Connection.setTransactionIsolation(...)` и возвращает прежний уровень по завершении. Для участвующей (присоединяющейся) транзакции уровень **игнорируется** — действует уровень внешней (с `validateExistingTransaction=true` у менеджера будет исключение при несовпадении). В PostgreSQL на REPEATABLE READ/SERIALIZABLE конфликты дают `40001 serialization_failure` (а SERIALIZABLE ещё и при read-only аномалиях) — код **обязан** повторять транзакцию целиком (Spring транслирует в `CannotAcquireLockException`/`ConcurrencyFailureException` → ретрай снаружи транзакции, как в задаче 16). Также на этих уровнях снимок берётся на первом запросе и держится до конца — длинные транзакции растят bloat.
