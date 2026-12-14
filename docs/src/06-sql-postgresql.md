# Блок 6. SQL и PostgreSQL

> **Цель блока:** писать корректные запросы (JOIN, NULL, группировки, оконные функции), понимать индексы и планы выполнения, а главное — MVCC, уровни изоляции, аномалии и блокировки в PostgreSQL так, чтобы уверенно объяснять конкурентное поведение.
>
> **Нужно для вакансий Novera:** все вакансии (PostgreSQL указан везде), особенно Java Backend Developer и Java / AI Engineer (pgvector, гибридный поиск — блок 14).
>
> **Время:** 90 минут. **Приоритет:** P1.
>
> **Слабое место из мок-интервью:** называть аномалии точно и знать, какой уровень изоляции какую аномалию предотвращает в **PostgreSQL** (а не «по стандарту»). Задачи 16–21 и 28 — обязательны. Задачи 29–36 пишутся с нуля в модуле `sql-practice`. Все запросы и поведение проверены на PostgreSQL 16/17.
>
> **Привычка ответа:** *что произойдёт → почему → варианты → компромиссы.*

Обозначения: **[Открытый]**, **[Тест]**, **[Код]**, **[Баг]**, **[Дизайн]**, **[Дожим]**.

Схема для задач:
```sql
create table users  (id int primary key, name text);
create table orders (id int primary key, user_id int, status text, amount numeric);
insert into users  values (1,'Ann'), (2,'Bob'), (3,'Cid');
insert into orders values (10,1,'PAID',100), (11,1,'NEW',50), (12,2,'NEW',70);

create table ticket (id int primary key, route text, price numeric, discount numeric, sold_on date);
insert into ticket values
 (1,'MSQ-MOW',100,null,'2026-12-01'), (2,'MSQ-MOW',100,10,'2026-12-01'),
 (3,'MSQ-MOW', 80,null,'2026-12-02'), (4,'MSQ-VNO', 50, 5,'2026-12-02'),
 (5,'MSQ-VNO', 40,null,'2026-12-03'), (6,'MSQ-VNO', 40,null,'2026-12-03');
```

## Теория коротко

Сначала прочитайте этот раздел, потом решайте задачи. Здесь собраны темы блока простыми словами.

### 1. JOIN и NULL

**Простыми словами.** `INNER JOIN` оставляет только строки, у которых есть пара. `LEFT JOIN` оставляет все строки левой таблицы, а если пары нет — подставляет NULL.

`WHERE` применяется **после** соединения. Если в `WHERE` стоит условие на правую таблицу, строки с NULL отбрасываются, и `LEFT JOIN` превращается в `INNER JOIN`. Условие в `ON` фильтрует только присоединяемые строки.

```sql
-- пользователи без заказов тоже попадут? Нет: WHERE o.status = 'NEW' уберёт NULL
SELECT u.name FROM users u LEFT JOIN orders o ON o.user_id = u.id WHERE o.status = 'NEW';
-- правильно для «все пользователи + их NEW-заказы»:
SELECT u.name FROM users u LEFT JOIN orders o ON o.user_id = u.id AND o.status = 'NEW';
```

**NULL** — «неизвестно». Любое сравнение с NULL даёт NULL, а не true/false: `NULL = NULL` → NULL. Проверять через `IS NULL` / `IS NOT NULL`. `NOT IN (..., NULL)` не возвращает строк. Агрегаты (`SUM`, `AVG`, `COUNT(col)`) пропускают NULL, а `COUNT(*)` считает все строки.

**Типичная ошибка.** Писать `= NULL` вместо `IS NULL`.

### 2. Порядок выполнения SELECT, GROUP BY, HAVING

**Простыми словами.** SQL пишется в одном порядке, а выполняется в другом:

1. `FROM` / `JOIN`
2. `WHERE`
3. `GROUP BY`
4. `HAVING`
5. `SELECT` (оконные функции вычисляются здесь)
6. `DISTINCT`
7. `ORDER BY`
8. `LIMIT` / `OFFSET`

Поэтому псевдоним из `SELECT` нельзя использовать в `WHERE`, но можно в `ORDER BY`.

`WHERE` фильтрует строки **до** группировки, `HAVING` — группы **после**.

```sql
SELECT route, count(*) FROM ticket WHERE price > 50 GROUP BY route HAVING count(*) > 1;
```

Дубликаты ищут группировкой:

```sql
SELECT route, sold_on, count(*) FROM ticket GROUP BY route, sold_on HAVING count(*) > 1;
```

**Типичная ошибка.** Использовать `WHERE count(*) > 1`.

### 3. Ключи и ограничения

- `PRIMARY KEY` — уникальный и NOT NULL; в PostgreSQL автоматически создаёт уникальный B-tree индекс.
- `UNIQUE` — уникальность; в PostgreSQL несколько NULL допустимы (NULL не равен NULL), если не указано `NULLS NOT DISTINCT` (PG 15+).
- `FOREIGN KEY` — ссылка на другую таблицу; индекс на ссылающемся столбце автоматически **не** создаётся.
- `CHECK` — условие на строку.

**Типичная ошибка.** Думать, что внешний ключ сам создаёт индекс.

### 4. Оконные функции

**Простыми словами.** Оконная функция считает значение по набору строк («окну»), но **не схлопывает** строки, в отличие от `GROUP BY`.

```sql
SELECT route, id, price,
       row_number() OVER (PARTITION BY route ORDER BY price DESC) AS rn
FROM ticket;
```

- `row_number()` — уникальный номер 1, 2, 3;
- `rank()` — одинаковые значения получают одинаковый ранг, дальше пропуск;
- `dense_rank()` — без пропуска;
- `lag()` / `lead()` — значение предыдущей/следующей строки;
- `sum(...) OVER (ORDER BY ...)` — нарастающий итог.

Топ-N в группе: посчитать `row_number()` в подзапросе и отфильтровать `WHERE rn <= N` снаружи (в `WHERE` того же уровня оконную функцию использовать нельзя).

**Рамка окна.** Если у окна есть `ORDER BY`, рамка по умолчанию — `RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW`. `RANGE` включает все строки с тем же значением `ORDER BY` (peers), поэтому при дубликатах нарастающий итог «прыгает». `ROWS` считает физические строки.

**Типичная ошибка.** Фильтровать оконную функцию в `WHERE` того же запроса.

### 5. Индексы

**Простыми словами.** Индекс — отдельная структура для быстрого поиска, как алфавитный указатель в книге. Основной тип — **B-tree**: сбалансированное дерево, подходит для `=`, `<`, `>`, `BETWEEN`, `ORDER BY`, `LIKE 'abc%'`.

Другие типы: **Hash** (только равенство), **GIN** (массивы, jsonb, полнотекстовый поиск), **GiST** (геометрия, диапазоны, исключения), **BRIN** (очень большие таблицы с естественным порядком).

Составной индекс `(a, b)` работает для условий по `a` и по `a` + `b`, но обычно не для условия только по `b`.

Индекс **не** используется или используется хуже, если:

- к столбцу применена функция: `WHERE lower(name) = 'ann'` (нужен функциональный индекс);
- `LIKE '%abc'` — шаблон начинается с %;
- неявное приведение типов;
- условие выбирает большую часть таблицы — тогда дешевле seq scan.

Виды:

- **частичный**: `CREATE INDEX ON orders(user_id) WHERE status = 'NEW';`
- **покрывающий**: `INCLUDE (amount)` — позволяет index-only scan;
- **функциональный**: `CREATE INDEX ON users (lower(name));`

**Типичная ошибка.** Создавать индекс на каждый столбец: индексы замедляют запись и занимают место.

### 6. EXPLAIN ANALYZE

**Простыми словами.** `EXPLAIN` показывает план, `EXPLAIN ANALYZE` **выполняет** запрос и показывает реальное время и число строк.

```sql
EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM orders WHERE user_id = 1;
```

На что смотреть:

- тип узла: `Seq Scan`, `Index Scan`, `Bitmap Heap Scan`, `Nested Loop`, `Hash Join`, `Merge Join`;
- `rows` (оценка) против `actual rows` — сильное расхождение значит устаревшую статистику (`ANALYZE`);
- `Buffers: shared read` — чтения с диска;
- сортировки на диске (`Sort Method: external merge`).

**Внимание:** `EXPLAIN ANALYZE` для `UPDATE`/`DELETE` реально меняет данные — оборачивайте в транзакцию с `ROLLBACK`.

### 7. MVCC

**Простыми словами.** MVCC (multi-version concurrency control) — PostgreSQL хранит несколько версий строки. Читатели не блокируют писателей, писатели не блокируют читателей.

Как работает:

1. У каждой версии строки есть `xmin` (кто создал) и `xmax` (кто удалил/заменил).
2. `UPDATE` создаёт новую версию, старая остаётся для тех, кто её ещё видит.
3. Транзакция видит версии по своему **снимку** (snapshot).
4. Старые, никому не нужные версии убирает **VACUUM**.

Долгие транзакции и брошенные слоты репликации мешают VACUUM удалять старые версии — таблицы и индексы «распухают» (bloat).

**Типичная ошибка.** Оставлять транзакцию открытой надолго («idle in transaction»).

### 8. Уровни изоляции в PostgreSQL

| Уровень | Что происходит в PostgreSQL |
|---|---|
| READ UNCOMMITTED | Ведёт себя как READ COMMITTED |
| READ COMMITTED (по умолчанию) | Каждый **оператор** видит новый снимок на момент своего начала |
| REPEATABLE READ | Снимок один на всю **транзакцию**; phantom read в PostgreSQL не возникает; возможны ошибки сериализации при конфликте записи и write skew |
| SERIALIZABLE | Как REPEATABLE READ + отслеживание опасных зависимостей (SSI); возможны откаты с SQLSTATE 40001 |

Аномалии:

- **non-repeatable read** — одна транзакция дважды читает строку и видит разное;
- **phantom** — повторный запрос по условию даёт другой набор строк;
- **lost update** — запись одной транзакции затирает запись другой, сделанную на основе тех же прочитанных данных;
- **write skew** — транзакции читают пересекающиеся данные, пишут **разные** строки и вместе нарушают правило.

```text
Дежурства: правило «хотя бы один врач на смене». Сейчас двое.
T1: считает врачей = 2 → снимает врача A
T2: считает врачей = 2 → снимает врача B
Итог на REPEATABLE READ: 0 врачей — write skew
```

На REPEATABLE READ при конфликте обновления одной строки PostgreSQL выдаёт `could not serialize access due to concurrent update`.

**Типичная ошибка.** Пересказывать поведение уровней «по стандарту», а не по PostgreSQL.

### 9. Блокировки

- Изменение строки (`UPDATE`, `DELETE`, `SELECT FOR UPDATE`) ставит блокировку строки до конца транзакции.
- `FOR UPDATE` — для последующего изменения; `FOR SHARE` — запретить изменение другим.
- `SKIP LOCKED` — пропустить уже заблокированные строки: удобно для очереди задач с несколькими воркерами.
- `NOWAIT` — не ждать, а сразу вернуть ошибку.

```sql
SELECT * FROM jobs WHERE status = 'NEW' ORDER BY id LIMIT 1 FOR UPDATE SKIP LOCKED;
```

**Дедлок** — транзакции ждут блокировки друг друга. PostgreSQL обнаруживает его и откатывает одну из них. Профилактика: блокировать строки в одном порядке.

**Advisory locks** — блокировки по произвольному числу, которые приложение берёт само: `pg_advisory_lock(42)` или на время транзакции `pg_advisory_xact_lock(42)`.

**Типичная ошибка.** Брать блокировки в разном порядке в разных местах кода.

### 10. Пагинация, UPSERT, ограничения

**OFFSET** заставляет БД прочитать и отбросить все пропущенные строки — чем дальше страница, тем медленнее. **Keyset** (seek) пагинация продолжает с последнего значения:

```sql
SELECT * FROM ticket WHERE (sold_on, id) > ('2026-12-02', 4) ORDER BY sold_on, id LIMIT 20;
```

**UPSERT**:

```sql
INSERT INTO users(id, name) VALUES (1, 'Ann')
ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name;
```

**Ограничения целостности для бронирований:** уникальность места, exclusion constraint по диапазонам (`EXCLUDE USING gist` с `btree_gist`) для пересекающихся интервалов, `CHECK`.

**«Запрос тормозит в проде»:** сравнить план и статистику, проверить индексы, bloat, блокировки (`pg_stat_activity`, `pg_locks`), `pg_stat_statements`.

**MariaDB/MySQL (InnoDB):** по умолчанию REPEATABLE READ; в REPEATABLE READ используются next-key/gap locks; другие особенности DDL и блокировок.

### Шпаргалка

| Тема | Что помнить |
|---|---|
| LEFT JOIN + WHERE | Условие на правую таблицу в WHERE убирает NULL-строки |
| NULL | Сравнивать через IS NULL; NOT IN с NULL опасен |
| Порядок SELECT | FROM → WHERE → GROUP BY → HAVING → SELECT → ORDER BY → LIMIT |
| Окна | Не схлопывают строки; фильтр по rn — во внешнем запросе |
| B-tree | =, диапазоны, сортировка, LIKE 'abc%' |
| Составной индекс | Работает слева направо |
| MVCC | Версии строк; читатели не блокируют писателей; VACUUM |
| По умолчанию | READ COMMITTED: снимок на каждый оператор |
| REPEATABLE READ | Снимок на транзакцию; write skew возможен |
| SERIALIZABLE | SSI, откаты 40001, нужен retry |
| SKIP LOCKED | Очередь задач на нескольких воркерах |
| Keyset | Быстрее OFFSET на глубоких страницах |

## Уровень 1 — база

### 1. [Код] LEFT JOIN и WHERE

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```sql
-- (A)
select u.name, o.id from users u
left join orders o on o.user_id = u.id
where o.status = 'PAID';
-- (B)
select u.name, o.id from users u
left join orders o on o.user_id = u.id and o.status = 'PAID';
```
Сколько строк вернёт каждый запрос и почему они разные? Задача: «все пользователи и их оплаченные заказы, если есть» — какой запрос верный?

### 2. [Код] NULL-семантика

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```sql
select count(*), count(discount), avg(discount), sum(discount) from ticket;  -- (1)
select count(*) from ticket where discount <> 10;                             -- (2)
select count(*) from ticket where id not in (select discount from ticket);    -- (3)
select count(*) from ticket t
 where not exists (select 1 from ticket x where x.discount = t.id);           -- (4)
```
Что вернёт каждый запрос?

### 3. [Код] WHERE vs HAVING

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Напишите запрос: пользователи, у которых больше 1 заказа в статусе `NEW` или `PAID`, с суммой заказов. Объясните разницу между `WHERE` и `HAVING`. Можно ли в `WHERE` использовать алиас из `SELECT`?

### 4. [Открытый] Логический порядок выполнения SELECT

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

В каком логическом порядке выполняются `FROM/JOIN`, `WHERE`, `GROUP BY`, `HAVING`, оконные функции, `SELECT`, `DISTINCT`, `ORDER BY`, `LIMIT`? Почему оконную функцию нельзя использовать в `WHERE`?

### 5. [Код] Поиск дубликатов

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

В таблице `ticket_import(id, external_id, payload, created_at)` из-за бага появились дубли по `external_id`. Напишите (а) запрос, находящий дубли; (б) запрос, удаляющий все дубли, кроме самой ранней записи; (в) как не допустить этого впредь.

### 6. [Тест] Ключи и индексы в PostgreSQL

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Какие утверждения верны?
- A) `PRIMARY KEY` автоматически создаёт уникальный B-tree индекс.
- B) `FOREIGN KEY` автоматически создаёт индекс на ссылающемся столбце.
- C) `UNIQUE`-ограничение допускает несколько строк с `NULL` в этом столбце (по умолчанию).
- D) Индекс всегда ускоряет запрос.
- E) Каждый индекс замедляет INSERT/UPDATE/DELETE.

## Уровень 2 — middle

### 7. [Код] Оконные функции: топ-N в группе

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/sql/SqlLab.java`, метод `rankByDepartment()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Найдите 2 самых дорогих билета на каждом маршруте. Что вернут `row_number()`, `rank()`, `dense_rank()` для маршрута MSQ-MOW (цены 100, 100, 80)? Какую функцию выбрать, если «при равенстве цен показать все»?

### 8. [Код] Нарастающий итог и LAG

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/sql/SqlLab.java`, метод `rankByDepartment()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest` (нарастающий итог)

Выручка по дням, нарастающий итог и разница с предыдущим днём одним запросом.

### 9. [Код] Ловушка рамки окна

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```sql
select id, price,
       last_value(price) over (order by price) as lv
from ticket order by price, id;
```
Ожидали в `lv` максимальную цену (100) во всех строках. Что получится на самом деле и почему? Как исправить?

### 10. [Открытый] B-tree

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Как устроен B-tree индекс? Какие операции он поддерживает? Для составного индекса `(status, created_at)` — какие запросы его используют эффективно? Почему важен порядок колонок? Что изменилось в PostgreSQL 18?

### 11. [Тест] Будет ли использован индекс

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Есть индексы: `idx1 (status, created_at)`, `idx2 (email)`, PK `(id)`. Какие условия **могут** эффективно использовать индекс?
- A) `where status = 'PENDING' and created_at > now() - interval '1 day'`
- B) `where created_at > now() - interval '1 day'`
- C) `where lower(email) = 'a@b.by'`
- D) `where status = 'PENDING' order by created_at desc limit 20`
- E) `where id + 1 = 100`
- F) `where email like 'ivan%'` (база с collation `en_US.UTF-8`)

### 12. [Открытый] Типы индексов

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Когда использовать Hash, GIN, GiST, BRIN? Какой индекс для: поиска по `jsonb` (`payload @> '{"type":"refund"}'`), полнотекстового поиска, `LIKE '%ivan%'`, таблицы логов на 2 млрд строк с фильтром по времени, векторного поиска (pgvector)?

### 13. [Код] Чтение EXPLAIN ANALYZE

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/sql/SqlLab.java`, метод `ensureIndexes()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest` (индекс и план)

```
 Limit (actual rows=20 loops=1)
   ->  Gather Merge (actual rows=20 loops=1)
         Workers Planned: 2
         ->  Sort (actual rows=17 loops=3)
               Sort Key: created_at
               ->  Parallel Seq Scan on booking (actual rows=24 loops=3)
                     Filter: ((status = 'PENDING') AND (created_at > (now() - '1 day'::interval)))
                     Rows Removed by Filter: 333309
                     Buffers: shared hit=8334
 Execution Time: 29.104 ms
```
Запрос: `select * from booking where status='PENDING' and created_at > now() - interval '1 day' order by created_at limit 20;` (1 млн строк). Что происходит? Какой индекс создать и как изменится план? В чём разница между `EXPLAIN` и `EXPLAIN ANALYZE`, и почему `EXPLAIN ANALYZE` для `UPDATE` опасен?

### 14. [Открытый] Частичные, покрывающие и функциональные индексы

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что такое partial index, covering index (`INCLUDE`), expression index? Что такое index-only scan и при чём тут visibility map и VACUUM?

### 15. [Открытый] MVCC в PostgreSQL

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/PessimisticSeatBooking.java`, `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/OptimisticSeatBooking.java`, `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/AtomicSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Как PostgreSQL хранит версии строк? Что такое `xmin`/`xmax`, снимок (snapshot)? Что физически происходит при UPDATE и DELETE? Зачем VACUUM, что такое bloat и HOT-update? Почему «читатели не блокируют писателей»?

### 16. [Тест] Изоляция в PostgreSQL (слабое место)

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/OptimisticSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Отметьте, какие аномалии **возможны** в PostgreSQL на каждом уровне:

| Аномалия | READ COMMITTED | REPEATABLE READ | SERIALIZABLE |
|---|---|---|---|
| Dirty read | ? | ? | ? |
| Non-repeatable read | ? | ? | ? |
| Phantom read | ? | ? | ? |
| Lost update (read-modify-write) | ? | ? | ? |
| Write skew | ? | ? | ? |

Что будет при `SET TRANSACTION ISOLATION LEVEL READ UNCOMMITTED`?

### 17. [Код] Назовите аномалию (слабое место)

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/PessimisticSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Для каждого сценария назовите аномалию точно:
1. T1 читает баланс = 100. T2 меняет на 50 и коммитит. T1 в той же транзакции снова читает — 50.
2. T1 считает `count(*)` бронирований поезда = 10. T2 вставляет бронирование и коммитит. T1 повторяет `count(*)` — 11.
3. T1 и T2 читают остаток мест = 5, каждая записывает `5 - 1 = 4`. Итог 4 вместо 3.
4. Правило: «хотя бы один врач на дежурстве». Дежурят двое. T1 и T2 одновременно проверяют `count(on_call) = 2` и снимают каждый **себя**. Итог — никого.
5. T1 читает строку, изменённую T2, которая потом откатилась.

### 18. [Код] Write skew на REPEATABLE READ и SERIALIZABLE

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/AtomicSeatBooking.java`, метод `book()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

```sql
create table doctors(name text primary key, on_call bool);
insert into doctors values ('alice', true), ('bob', true);
-- T1:                                         -- T2 (параллельно):
begin isolation level repeatable read;         begin isolation level repeatable read;
select count(*) from doctors where on_call;    select count(*) from doctors where on_call;
-- видит 2, можно уходить                      -- видит 2
update doctors set on_call=false               update doctors set on_call=false
  where name='alice';                            where name='bob';
commit;                                        commit;
```
Чем закончится на REPEATABLE READ? А на SERIALIZABLE? Как защититься без SERIALIZABLE?

### 19. [Открытый] Блокировки строк и таблиц

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Чем отличаются `FOR UPDATE`, `FOR NO KEY UPDATE`, `FOR SHARE`, `FOR KEY SHARE`? Какую блокировку берёт обычный `UPDATE`? Почему вставка в дочернюю таблицу с FK может ждать? Какие операции DDL опасны на живой таблице и как делать миграции без простоя?

### 20. [Код] Очередь задач на SKIP LOCKED

**Где решать:** модуль `postgres-concurrency`, файл `postgres-concurrency/src/main/java/dev/novera/trainer/pg/jobs/JobQueue.java`, метод `claim()`, тест `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

Таблица `job(id, status, payload, attempts, locked_until)`. Несколько инстансов сервиса должны разбирать задачи без дублей и без ожидания друг друга. Напишите запрос захвата пачки. Почему простого `FOR UPDATE` недостаточно? Что будет, если воркер упал посередине?

### 21. [Код] Дедлок

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

```sql
-- T1                                   -- T2
begin;                                  begin;
update acc set bal=bal-1 where id=1;    update acc set bal=bal-1 where id=2;
update acc set bal=bal+1 where id=2;    update acc set bal=bal+1 where id=1;
```
Что сделает PostgreSQL, через какое время, что получит приложение? Как предотвратить?

## Уровень 3 — глубина

### 22. [Код] Пагинация OFFSET vs keyset

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Почему `ORDER BY created_at LIMIT 20 OFFSET 100000` медленный? Напишите keyset-пагинацию (с учётом одинаковых `created_at`). Какие у неё ограничения?

### 23. [Код] UPSERT

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Напишите атомарный счётчик просмотров `page_views(page_id PK, views)` через `INSERT ... ON CONFLICT`. Чем отличается `DO NOTHING` от `DO UPDATE`? Что вернёт `RETURNING` при `DO NOTHING` в случае конфликта? Почему UPSERT безопаснее, чем «SELECT, потом INSERT или UPDATE»?

### 24. [Открытый] Advisory locks

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Что такое advisory locks? Чем `pg_advisory_lock` отличается от `pg_advisory_xact_lock`? Пример применения (например, «только один инстанс запускает ночную джобу»). Какие подводные камни с пулом соединений (PgBouncer в transaction mode)?

### 25. [Дизайн] Ограничения целостности для бронирований

**Где решать:** устно или на бумаге, схема + компромиссы

Спроектируйте таблицы для продажи мест в поезде так, чтобы **БД сама** не позволила продать одно место дважды на один рейс, при этом отменённые брони не мешали. А если место продаётся на участки маршрута (Минск→Орша и Орша→Москва — одно место)?

### 26. [Дожим] «Запрос тормозит в проде»

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

«Локально 5 мс, в проде 5 с» → «Что проверите первым?» → «План другой — почему?» → «Первые 5 вызовов быстрые, потом медленные — что это?» → «План нормальный, но всё равно медленно иногда?»

### 27. [Открытый] Долгие транзакции и VACUUM

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

Почему транзакция, «висящая» в состоянии `idle in transaction` час, вредит всей базе, даже если ничего не блокирует? Как найти такие сессии и защититься? Что такое transaction ID wraparound?

### 28. [Дожим] MariaDB/MySQL vs PostgreSQL

**Где решать:** в голове или на бумаге, код можно проверить в `jshell`

У вас есть опыт с MariaDB. «Сценарий lost update с бронированием из блока 5 запустили на InnoDB с уровнем по умолчанию — что будет?» → «Чем REPEATABLE READ в InnoDB отличается от PostgreSQL?» → «Что такое gap locks и next-key locks?» → «Что поменялось в свежих версиях MariaDB?»

## Написать запрос с нуля

Схема и данные для задач 29–36 создаёт тест. В файле модуля `sql-practice` замените заготовку одним `SELECT` и уберите строку с маркером `exercise`. Пока маркер на месте, тест бросает `UnsupportedOperationException("exercise")`.

### 29. [Код] Клиенты с не больше чем 5 счетами

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/01-clients-at-most-five.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`bank_client(id, name)`, `bank_account(id, client_id)`. Верните `client_id`, `name`, `accounts` для клиентов, у которых счетов не больше 5, **включая тех, у кого счетов нет**. В сиде: Ann — 0, Bob — 2, Cid — 6, Dee — 5.

### 30. [Код] Вторая зарплата

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/02-second-highest-salary.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`salary_employee(id, name, salary)`. Зарплата бывает `NULL`. Одинаковые суммы — одна ступенька. Нужна одна строка: вторая по величине сумма, колонка `salary`. В сиде это 200 (выше только 300, 200 встречается дважды, `NULL` не считается).

### 31. [Код] Нарастающий остаток

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/03-running-balance.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`ledger_entry(id, account_id, amount)`. Для каждой проводки посчитайте остаток счёта после неё. Рамка окна — `ROWS`, порядок — `id` внутри счёта. Колонки: `id`, `account_id`, `amount`, `balance`.

### 32. [Код] Топ-2 в отделе

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/04-top-n-per-group.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`dept_employee(id, dept, salary)`. Две самые большие зарплаты в каждом отделе. При равной зарплате раньше идёт меньший `id`. Колонки: `id`, `dept`, `salary`.

### 33. [Код] Сеансы со свободными местами

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/05-sessions-free-seats.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`movie_session(id, title, capacity)`, `movie_ticket(id, session_id)`. Сеансы, где свободных мест больше нуля, включая сеансы без единого билета. Полностью проданные не показывать. Колонки: `session_id`, `title`, `free_seats`.

### 34. [Код] Дубликаты почты

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/06-duplicate-emails.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`person_email(id, email)`. Адреса, которые встречаются больше одного раза, и число копий. Колонки: `email`, `copies`.

### 35. [Код] Острова дней

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/07-gaps-and-islands.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`login_day(user_id, day)`. Непрерывные серии календарных дней одного пользователя. Дырка хотя бы в один день начинает новый остров. Колонки: `user_id`, `start_day`, `end_day`, `days`.

### 36. [Код] Покупатели без заказов

**Где решать:** модуль `sql-practice`, файл `sql-practice/src/main/resources/sql/08-customers-without-orders.sql`, тест `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

`shop_customer(id, name)`, `shop_order(id, client_id)`. Клиенты, у которых нет заказов. В заказах встречается `client_id IS NULL`. Колонки: `client_id`, `name`.

---

## Ответы и разбор {: .answers}

### 1. LEFT JOIN и WHERE

**Коротко**

(A) — **1 строка** (`Ann | 10`); (B) — **3 строки** (`Ann | 10`, `Bob | NULL`, `Cid | NULL`). Для задачи верен **(B)**.

**На пальцах**

LEFT JOIN — это «все пользователи, и к ним заказы, если есть». Если потом в `WHERE` написать «заказ оплачен», пользователи без заказов выпадут: у них в колонке заказа пусто, а «пусто = оплачен» — неправда.

**Как это работает**

1. В (A) `WHERE` применяется после соединения.
2. Для Bob и Cid `o.status` = NULL → `NULL = 'PAID'` → не TRUE → строки отброшены.
3. LEFT JOIN фактически превратился во внутренний (INNER JOIN).
4. В (B) условие — часть соединения: не подошедшие заказы не присоединяются, но пользователь остаётся.

**Что сказать на собесе / глубже**

Правило:

- фильтры по правой таблице LEFT JOIN — в `ON`;
- в `WHERE` — только `o.id IS NULL`: поиск «пользователей без заказов» (anti-join).

### 2. NULL-семантика

**Коротко**

NULL — это «неизвестно», а не ноль и не пустая строка. Поэтому сравнения с NULL дают не true и не false, а «неизвестно», и агрегаты ведут себя по-разному.

**На пальцах**

Если про скидку ничего не известно, нельзя сказать ни «она равна 10», ни «она не равна 10». Ответ будет «не знаю», и такая строка не пройдёт фильтр.

**Как это работает**

1. `6 | 2 | 7.5 | 15` — `count(*)` считает строки, а `count(col)`/`avg`/`sum` игнорируют NULL. Поэтому avg = 15/2, а не 15/6!
2. `1` — для строк с `discount = NULL` выражение `NULL <> 10` = NULL → они не попадают. Остаётся только строка с 5.
3. **`0`** — `NOT IN` со списком, содержащим NULL: `id NOT IN (10, NULL, 5, ...)` = `id <> 10 AND id <> NULL AND ...` → никогда не TRUE. Классическая ловушка.
4. `5` — `NOT EXISTS` корректно работает с NULL. Исключена только строка id=5, так как есть discount = 5.

**Что сказать на собесе / глубже**

- Для «не равно 10, включая NULL»: `discount is distinct from 10`.
- Правило: вместо `NOT IN (подзапрос)` — `NOT EXISTS`.

### 3. WHERE vs HAVING

**Коротко**

`WHERE` фильтрует строки **до** группировки, `HAVING` фильтрует группы **после** агрегации.

**На пальцах**

`WHERE` — отобрать нужные чеки до подсчёта. `HAVING` — после подсчёта оставить только тех покупателей, у кого чеков больше одного.

**Как это работает**

```sql
select u.id, u.name, count(*) as cnt, sum(o.amount) as total
from users u
join orders o on o.user_id = u.id
where o.status in ('NEW', 'PAID')      -- фильтр строк ДО группировки
group by u.id, u.name
having count(*) > 1;                   -- фильтр групп ПОСЛЕ агрегации
```
Запрос вернёт Ann: 2 заказа, 150.

- `WHERE` не видит агрегатов.
- `HAVING` — фильтр по группам.

**Что сказать на собесе / глубже**

- Условия по строкам лучше ставить в `WHERE`: меньше данных попадёт в агрегацию.
- Алиас из `SELECT` в `WHERE` нельзя (вычисляется позже). PostgreSQL разрешает алиасы в `ORDER BY` и `GROUP BY`, но не в `HAVING`/`WHERE`.
- В PostgreSQL можно `group by u.id` без `u.name`, если `id` — PK (функциональная зависимость).

### 4. Порядок выполнения

**Коротко**

SQL пишется в одном порядке, а логически выполняется в другом: сначала данные собираются и фильтруются, потом группируются, и только потом формируется `SELECT`.

**На пальцах**

Как рецепт: сначала берут продукты (FROM), отбирают годные (WHERE), раскладывают по кучкам (GROUP BY), и лишь потом красиво выкладывают на тарелку (SELECT).

**Как это работает**

Логический порядок:
`FROM/JOIN → WHERE → GROUP BY → агрегаты → HAVING → оконные функции → SELECT (выражения) → DISTINCT → ORDER BY → LIMIT/OFFSET`.

**Что сказать на собесе / глубже**

- Оконные функции вычисляются после `WHERE`/`HAVING`, поэтому фильтр по `row_number()` делают во внешнем запросе или CTE (`where rn <= 2`).
- Оптимизатор может менять физический порядок, но логическая семантика остаётся.

### 5. Дубликаты

**Коротко**

Найти дубли — группировкой с `HAVING count(*) > 1`. Удалить лишние — пронумеровать строки внутри каждой группы через `row_number()` и удалить всё, кроме первой. Защититься от новых дублей — уникальным индексом.

**На пальцах**

В стопке билетов с одинаковыми номерами оставляем самый ранний, остальные выбрасываем. А потом ставим правило «номер билета уникален», чтобы дубли больше не появлялись.

**Как это работает**

```sql
-- (а)
select external_id, count(*) from ticket_import
group by external_id having count(*) > 1;
-- (б) оставить самую раннюю
delete from ticket_import t
using (
  select id, row_number() over (partition by external_id order by created_at, id) as rn
  from ticket_import
) d
where t.id = d.id and d.rn > 1;
-- (в)
create unique index concurrently ux_ticket_import_external on ticket_import(external_id);
```
И вставка через `INSERT ... ON CONFLICT (external_id) DO NOTHING` — идемпотентный импорт.

**Что сказать на собесе / глубже**

- `order by created_at, id`: `id` — тай-брейкер (разрешение ничьей) для детерминизма.
- `CONCURRENTLY` — чтобы не блокировать запись. Нельзя внутри транзакции. При ошибке остаётся INVALID-индекс, который надо удалить.

### 6. Ключи и индексы

**Коротко**

Верно: **A, C, E**.

- **A** — верно.
- **B** — **нет**: в PostgreSQL индекс на FK-столбце не создаётся автоматически.
- **C** — верно: по умолчанию NULL ≠ NULL.
- **D** — нет: на малых таблицах или при низкой селективности seq scan дешевле.
- **E** — верно.

**На пальцах**

Индекс — как алфавитный указатель в книге. Он ускоряет поиск, но его нужно поддерживать при каждом изменении. А если книга маленькая, быстрее просто пролистать её целиком.

**Как это работает**

- Без индекса на FK `DELETE` родителя и `JOIN` по FK делают seq scan (полный проход) дочерней таблицы и держат блокировки дольше. Почти всегда стоит создать индекс вручную.
- NULL в UNIQUE: по умолчанию NULL-значения считаются разными. В PostgreSQL 15+ есть `UNIQUE NULLS NOT DISTINCT`.
- Лишний индекс — оверхед на запись и место.

**Что сказать на собесе / глубже**

Селективность — доля строк, которые отбирает условие. Если условие отбирает большую часть таблицы, индекс не помогает.

### 7. Топ-N в группе

**Коротко**

«Топ-N в каждой группе» делают оконной функцией: нумеруют строки внутри каждой группы и оставляют первые N.

**На пальцах**

На каждом маршруте выстраиваем билеты по цене и берём два самых дорогих. Вопрос только в том, как считать места, если цены одинаковые.

**Как это работает**

```sql
select route, id, price from (
  select t.*, row_number() over (partition by route order by price desc, id) as rn
  from ticket t
) x where rn <= 2;
```
Для MSQ-MOW (100, 100, 80):

- `row_number` → 1, 2, 3;
- `rank` → 1, 1, 3 (с пропуском);
- `dense_rank` → 1, 1, 2.

**Что сказать на собесе / глубже**

- «Топ-2 строки» → `row_number` (ровно 2, с тай-брейкером для детерминизма).
- «Все с ценами в топ-2 значениях» → `dense_rank() <= 2` (вернёт 100, 100, 80).
- «Все, кто в первых двух местах с учётом равенства» → `rank() <= 2` (100, 100).
- Альтернатива на больших данных при индексе `(route, price desc)` — `LATERAL (... order by price desc limit 2)` по списку маршрутов.

### 8. Нарастающий итог

**Коротко**

Нарастающий итог — это оконная сумма `sum(...) over (order by ...)`. Разницу с предыдущим днём даёт `lag`.

**На пальцах**

Как копилка: каждый день записываем, сколько положили за день, и рядом — сколько всего накопилось с начала.

**Как это работает**

```sql
select sold_on,
       sum(price) as revenue,
       sum(sum(price)) over (order by sold_on) as cumulative,
       sum(price) - lag(sum(price)) over (order by sold_on) as diff_prev_day
from ticket
group by sold_on
order by sold_on;
```
Результат:

- `12-01: 200, 200, NULL`;
- `12-02: 130, 330, -70`;
- `12-03: 80, 410, -50`.

Оконные функции работают поверх результата группировки, поэтому `sum(sum(price))` легален.

**Что сказать на собесе / глубже**

Дожим: дни без продаж выпадут из результата. Чтобы их показать, нужен `generate_series` для календаря и `LEFT JOIN`.

### 9. Рамка окна

**Коротко**

`lv` равен цене **текущей строки** (с учётом «пиров» — строк с тем же ключом сортировки): 40, 40, 50, 80, 100, 100. Причина — рамка окна по умолчанию заканчивается на текущей строке.

**На пальцах**

Вы просили «последнее значение в окне», но окно по умолчанию заканчивается там, где вы сейчас стоите. Поэтому «последнее» — это вы сами.

**Как это работает**

1. При наличии `ORDER BY` рамка по умолчанию — `RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW`.
2. То есть «последнее значение» — это текущая строка и равные ей по ключу сортировки.
3. Поэтому `last_value` возвращает цену текущей строки.

**Что сказать на собесе / глубже**

Исправление:

- `last_value(price) over (order by price rows between unbounded preceding and unbounded following)`;
- или проще `max(price) over ()` / `first_value(price) over (order by price desc)`.

Та же рамка делает `sum() over (order by ...)` нарастающим итогом — это фича, а не баг.

### 10. B-tree

**Коротко**

B-tree — сбалансированное дерево, где ключи отсортированы. Оно быстро находит строки по равенству и диапазону и умеет отдавать данные в отсортированном виде.

**На пальцах**

Как алфавитный указатель: сначала смотрите на букву, потом на раздел, потом на страницу. За 3–4 шага находите нужное даже в огромной книге.

**Как это работает**

1. Дерево состоит из страниц по 8 КБ.
2. Внутренние страницы содержат ключи-разделители.
3. Листья содержат отсортированные ключи и ссылки (TID) на строки в куче.
4. Листья связаны в двусвязный список → эффективны диапазоны и сортировка в обе стороны.
5. Глубина обычно 3–4 уровня даже для сотен миллионов строк.

Что поддерживает: `=`, `<`, `<=`, `>`, `>=`, `BETWEEN`, `IN`, `IS NULL`, `LIKE 'abc%'` (при C-collation или `text_pattern_ops`), `ORDER BY` без сортировки, `min/max`.

**Что сказать на собесе / глубже**

Составной индекс `(status, created_at)`: данные отсортированы сначала по `status`, внутри — по `created_at`.

- Эффективно: `status = ?`; `status = ? AND created_at > ?`; `status = ? ORDER BY created_at LIMIT n` (без сортировки).
- Неэффективно: только `created_at > ?` — значения разбросаны по всем статусам.
- Правило: равенства — первыми, диапазон — последним; первой — колонка, по которой чаще фильтруют.

PostgreSQL 18 добавил **skip scan** для B-tree: запрос без условия на первую колонку может использовать индекс, «перепрыгивая» по её различным значениям. Это выгодно, когда у первой колонки мало различных значений (как у `status`). Но рассчитывать на это как на замену правильному индексу не стоит.

### 11. Будет ли использован индекс

**Коротко**

Да: **A, D**. Нет или неэффективно: **B, C, E, F**.

- **A** — да (`idx1`).
- **B** — по `idx1` неэффективно (до PG 18; в 18 возможен skip scan, так как статусов мало).
- **C** — нет: индекс по `email`, а условие по выражению `lower(email)`.
- **D** — да (`idx1`), ещё и без сортировки: scan backward (чтение индекса в обратном порядке).
- **E** — нет: выражение над колонкой.
- **F** — нет при не-C collation.

**На пальцах**

Указатель отсортирован по исходным словам. Если искать «слово в нижнем регистре», указатель не подходит: нужно сделать отдельный указатель по нижнему регистру.

**Как это работает**

1. Индекс используется, если условие можно сопоставить с порядком ключей индекса.
2. Функция или выражение над колонкой ломает это соответствие (C, E).
3. Условие только на вторую колонку составного индекса не даёт быстрого поиска (B).
4. Префиксный `LIKE` требует порядка, совместимого с побайтовым сравнением (F).

**Что сказать на собесе / глубже**

- Для C нужен `create index on users (lower(email))`.
- Для E пишите просто `id = 99`.
- Для F: B-tree по `text` с лингвистической сортировкой не подходит для префиксного `LIKE`. Нужен индекс с `text_pattern_ops` (`create index on users (email text_pattern_ops)`) или trigram GIN.

### 12. Типы индексов

**Коротко**

Кроме B-tree есть индексы под особые данные: Hash для равенства, GIN для «содержит ли», GiST для геометрии и диапазонов, BRIN для огромных упорядоченных таблиц, HNSW/IVFFlat для векторов.

**На пальцах**

Для обычного поиска по алфавиту хватает указателя B-tree. Для поиска «в каких книгах встречается слово» нужен предметный указатель (GIN). Для огромного журнала, где записи идут по времени, достаточно пометок «с какого по какое время на этой полке» (BRIN).

**Как это работает**

- **Hash** — только `=`. С PG 10 журналируется в WAL и безопасен. Редко выигрывает у B-tree (иногда меньше размер для длинных ключей).
- **GIN** (inverted, обратный индекс) — «элемент → список строк»: `jsonb` (`@>`, `?`), массивы, полнотекст (`tsvector @@ tsquery`), `pg_trgm` для `LIKE '%ivan%'`/`ILIKE`. Быстрый поиск, медленнее обновление (fastupdate, pending list).
- **GiST** — геометрия, диапазоны (`tstzrange &&`, exclusion constraints), KNN-поиск, тоже полнотекст/trgm (компактнее GIN, но медленнее поиск).
- **BRIN** — хранит min/max на блок страниц. Крошечный, идеален для огромных append-only таблиц, где значение коррелирует с физическим порядком (логи по времени).
- **pgvector**: `HNSW` (быстрый и точный приблизительный поиск, дольше строится и больше памяти) или `IVFFlat` (быстрее строится, нужен `lists` и данные до построения) — блок 14.

**Что сказать на собесе / глубже**

Ответы по задачам:

- jsonb → GIN (`jsonb_path_ops` для только `@>`);
- полнотекст → GIN по `tsvector`;
- `%ivan%` → GIN `gin_trgm_ops`;
- логи 2 млрд строк → BRIN по времени (+ партиционирование по месяцам);
- векторы → HNSW.

### 13. EXPLAIN ANALYZE

**Коротко**

Без индекса запрос читает весь миллион строк и сортирует. С индексом `(status, created_at)` он читает только нужные 20 строк прямо из индекса, и время падает с 29 мс до ~0,1 мс.

**На пальцах**

Без указателя приходится пролистать всю книгу и отложить подходящие страницы. С указателем сразу открываете нужные 20 страниц.

**Как это работает**

Индекса нет:

1. Параллельный последовательный проход всего миллиона строк (≈ 8 334 страницы).
2. Отброшено 333 309 × 3 строк ради 72 подходящих.
3. Затем сортировка и Gather Merge.
4. 29 мс сейчас, но время растёт линейно с таблицей и жрёт CPU/IO под нагрузкой.

Индекс `create index concurrently on booking (status, created_at);` → план:
```
Limit (actual rows=20)
  ->  Index Scan using booking_status_created_at_idx on booking (actual rows=20)
        Index Cond: ((status = 'PENDING') AND (created_at > (now() - '1 day'::interval)))
Execution Time: 0.097 ms
```
Сортировки нет — индекс уже упорядочен, а `LIMIT` останавливает скан после 20 строк.

**Что сказать на собесе / глубже**

- Ещё лучше для «очереди» — частичный индекс `on booking (created_at) where status = 'PENDING'`: он маленький, так как PENDING ~2%.
- `EXPLAIN` — только оценка планировщика. `EXPLAIN ANALYZE` **реально выполняет** запрос и показывает фактические строки, время и loops.
- Сравнивайте `rows` оценки и факта: расхождение на порядки = плохая статистика.
- Для `UPDATE/DELETE` `EXPLAIN ANALYZE` действительно изменит данные — оборачивайте в `BEGIN; EXPLAIN ANALYZE ...; ROLLBACK;`.
- Полезно `BUFFERS`: сколько страниц прочитано из кэша и с диска.

### 14. Специальные индексы

**Коротко**

Индекс можно сделать частичным (только для части строк), покрывающим (с дополнительными колонками) или по выражению. Тогда запрос иногда обходится вообще без чтения таблицы.

**На пальцах**

Частичный индекс — указатель только по нужным главам. Покрывающий — указатель, где рядом с номером страницы уже записан ответ, и открывать саму страницу не нужно.

**Как это работает**

- **Partial (частичный):** `create index on job (created_at) where status = 'NEW'`.
    - Индексируются только нужные строки.
    - Запрос должен содержать то же условие.
    - Также частичный UNIQUE: `unique (seat_id) where status = 'ACTIVE'`.
- **Covering (покрывающий):** `create index on orders (user_id) include (amount, status)` — нужные колонки лежат в листьях, запрос может обойтись без похода в кучу.
- **Expression (по выражению):** `create index on users (lower(email))`.

**Что сказать на собесе / глубже**

Index-only scan — ответ берётся только из индекса:

- но MVCC требует проверить видимость версии строки;
- если страница кучи помечена в **visibility map** как all-visible, проверка пропускается;
- visibility map обновляет VACUUM → на часто изменяемых таблицах без VACUUM index-only scan деградирует (в плане растёт `Heap Fetches`).

### 15. MVCC

**Коротко**

MVCC (многоверсионность) означает, что при изменении строки PostgreSQL не перезаписывает её, а создаёт новую версию. Каждый читатель видит ту версию, которая подходит его снимку, поэтому читатели и писатели не мешают друг другу.

**На пальцах**

Как в истории документа: старая версия не стирается, а рядом появляется новая. Кто начал читать раньше, видит старую версию, кто позже — новую.

**Как это работает**

1. Каждая версия строки (tuple) хранит `xmin` — id транзакции, создавшей версию, и `xmax` — id транзакции, удалившей или заменившей её (0, если жива).
2. Снимок (snapshot) — сведения о том, какие транзакции на момент снимка завершены.
3. Версия видна, если `xmin` закоммичен и виден в снимке, а `xmax` — нет.
4. **UPDATE = DELETE + INSERT:** старой версии ставится `xmax`, новая версия пишется (часто на ту же страницу).
5. Индексы тоже должны указывать на новую версию — кроме **HOT-update** (Heap-Only Tuple): если не менялись индексированные колонки и на странице есть место, индексы не трогаются.
6. DELETE только ставит `xmax`.
7. Мёртвые версии убирает **VACUUM** (autovacuum), когда они не видны ни одной активной транзакции. Иначе — **bloat** (раздувание таблиц и индексов, медленные сканы).

**Что сказать на собесе / глубже**

- Читатели читают подходящую версию из снимка и не ждут писателей; писатели не ждут читателей.
- Конфликтуют только писатель с писателем на одной строке. Блокировка строки хранится в самом tuple через `xmax`.
- Поэтому для часто обновляемых таблиц ставят `fillfactor < 100` и осторожно относятся к лишним индексам.

### 16. Изоляция в PostgreSQL

**Коротко**

По умолчанию PostgreSQL работает на READ COMMITTED. Чем выше уровень, тем меньше аномалий, но на REPEATABLE READ и SERIALIZABLE транзакции могут падать с ошибкой, и их нужно повторять.

**На пальцах**

Уровень изоляции — насколько строго база «закрывает глаза» на работу других. На низком уровне можно увидеть чужие свежие изменения между двумя чтениями. На высоком база следит строже и при конфликте отменяет одну из транзакций.

**Как это работает**

| Аномалия | READ COMMITTED | REPEATABLE READ | SERIALIZABLE |
|---|---|---|---|
| Dirty read | нет | нет | нет |
| Non-repeatable read | **да** | нет | нет |
| Phantom read | **да** | **нет** (в PG!) | нет |
| Lost update | **да** (молча) | нет — ошибка `40001` | нет |
| Write skew | да | **да** | нет — ошибка `40001` |

**Что сказать на собесе / глубже**

Особенности PostgreSQL относительно стандарта:

1. Dirty read невозможен вообще: `READ UNCOMMITTED` ведёт себя как `READ COMMITTED`.
2. REPEATABLE READ реализован как **Snapshot Isolation**: один снимок на всю транзакцию.
    - Поэтому нет фантомов (стандарт их допускает).
    - При попытке изменить строку, изменённую после снимка параллельной закоммиченной транзакцией, — `ERROR: could not serialize access due to concurrent update`.
3. SERIALIZABLE — **SSI** (Serializable Snapshot Isolation): отслеживает зависимости чтения/записи и откатывает одну из транзакций (`could not serialize access due to read/write dependencies among transactions`).

На RR и SERIALIZABLE приложение **обязано** уметь повторять транзакцию.

### 17. Назовите аномалию

**Коротко**

Главное — не путать аномалии. Если одна транзакция дважды читает и видит разное — это non-repeatable read или phantom. Если две транзакции пишут и одна запись затирает другую — lost update.

**На пальцах**

Non-repeatable read — вы дважды посмотрели на ценник, а он изменился. Lost update — два кассира одновременно переписали одну и ту же запись в журнале, и правка первого пропала.

**Как это работает**

1. **Non-repeatable read** — одна транзакция дважды читает одну строку, значения разные.
2. **Phantom read** — повторный запрос по условию возвращает другой **набор** строк.
3. **Lost update** — read-modify-write (прочитал — изменил — записал), одно из обновлений потеряно.
    - Не путать с п. 1: там никто ничего не теряет, транзакция просто видит свежие данные.
4. **Write skew** — обе транзакции читают пересекающиеся данные, пишут **разные** строки, инвариант нарушен. Ни одна строка не обновлялась дважды, поэтому RR не ловит.
5. **Dirty read** — чтение незакоммиченных данных (в PostgreSQL невозможно).

**Что сказать на собесе / глубже**

**Сильный ответ:** «это lost update, на RC в PostgreSQL он произойдёт молча; на RR вторая транзакция упадёт с serialization failure; исправлю атомарным `UPDATE ... SET seats = seats - 1 WHERE seats > 0` или `FOR UPDATE`, и вот компромиссы…».

### 18. Write skew

**Коротко**

Write skew — когда две транзакции читают общее условие, а меняют разные строки, и вместе нарушают правило. REPEATABLE READ его не ловит, SERIALIZABLE — ловит.

**На пальцах**

Два врача дежурят. Каждый смотрит: «дежурят двое, значит, я могу уйти». Оба уходят, и дежурить остаётся некому. Каждый менял только свою строку, поэтому конфликта записи нет.

**Как это работает**

- **REPEATABLE READ:**
    1. Обе транзакции закоммитятся → `alice = f, bob = f` — никто не дежурит (проверено).
    2. Строки разные, конфликта записи нет, снимки согласованы — SI это не ловит.
- **SERIALIZABLE:**
    1. Одна транзакция закоммитится.
    2. Вторая получит `ERROR: could not serialize access due to read/write dependencies among transactions`.
    3. Ретрай → увидит count = 1 и откажет.

**Что сказать на собесе / глубже**

Без SERIALIZABLE:

- материализовать конфликт: `SELECT ... FROM doctors WHERE on_call FOR UPDATE` — заблокировать **все** строки, участвующие в проверке. T2 будет ждать и затем увидит изменение (на RC); на RR получит ошибку сериализации;
- блокировать общую «родительскую» строку: `SELECT ... FROM shift WHERE id = ? FOR UPDATE` — смена как точка сериализации;
- выразить инвариант ограничением (не всегда возможно);
- advisory lock на ключ смены.

### 19. Блокировки

**Коротко**

PostgreSQL блокирует строки и таблицы с разной «силой». Сильные блокировки конфликтуют почти со всем, слабые — только с сильными. DDL может заблокировать таблицу так, что сервис «ляжет».

**На пальцах**

Слабая блокировка — «я читаю, не сносите здание». Сильная — «идёт ремонт, никому нельзя». Если ремонт встал в очередь за долгим чтением, все, кто пришёл после, тоже ждут.

**Как это работает**

Строчные (от сильной к слабой):

- `FOR UPDATE` — для удаления или изменения ключа;
- `FOR NO KEY UPDATE` — обычный `UPDATE`, не меняющий колонки уникальных ключей, берёт именно её;
- `FOR SHARE` — запрет изменений;
- `FOR KEY SHARE` — запрет удаления или изменения ключа. Её берёт проверка FK при вставке в дочернюю таблицу.

`KEY SHARE` совместим с `NO KEY UPDATE`. Поэтому вставка дочерней строки не конфликтует с обычным обновлением родителя, но ждёт `DELETE`, изменения PK родителя или `SELECT ... FOR UPDATE` по нему.

Табличные: `ACCESS SHARE` (SELECT), `ROW EXCLUSIVE` (DML), ..., `ACCESS EXCLUSIVE` (большинство `ALTER TABLE`, `DROP`, `TRUNCATE`, `VACUUM FULL`). Последняя конфликтует со всем, включая SELECT.

**Что сказать на собесе / глубже**

Опасность DDL: `ALTER TABLE` встаёт в очередь за долгим SELECT, а **все** новые запросы встают за ним → сервис «лежит».

Безопасные миграции:

- `SET lock_timeout = '3s'` + ретраи;
- `CREATE INDEX CONCURRENTLY`;
- добавление колонки с константным DEFAULT — мгновенно с PG 11;
- `NOT NULL` через `CHECK (...) NOT VALID` + `VALIDATE CONSTRAINT`;
- FK — `NOT VALID` + `VALIDATE`;
- переименования — через expand/contract: новая колонка, двойная запись, бэкфилл пачками, переключение, удаление старой.

### 20. SKIP LOCKED

**Коротко**

`SKIP LOCKED` позволяет нескольким воркерам брать задачи из одной таблицы, не мешая друг другу: занятые другими строки просто пропускаются.

**На пальцах**

На стойке лежит стопка заявок. Каждый сотрудник берёт верхнюю свободную заявку. Если заявку уже взял другой, он не ждёт, а берёт следующую.

**Как это работает**

```sql
with picked as (
  select id from job
  where status = 'NEW' or (status = 'IN_PROGRESS' and locked_until < now())
  order by id
  limit 50
  for update skip locked
)
update job j
set status = 'IN_PROGRESS', attempts = attempts + 1, locked_until = now() + interval '5 minutes'
from picked
where j.id = picked.id
returning j.id, j.payload;
```
1. Транзакция короткая: захватили и закоммитили.
2. Обработку делаем вне неё, затем `UPDATE ... SET status='DONE'`.
3. С простым `FOR UPDATE` все воркеры ждали бы блокировок первых строк — по сути последовательная работа.
4. `SKIP LOCKED` пропускает строки, заблокированные другими, — каждый берёт свою пачку.

**Что сказать на собесе / глубже**

- Падение воркера: статус `IN_PROGRESS` с истёкшим `locked_until` подберут снова → задача может выполниться повторно → обработка должна быть **идемпотентной**.
- `attempts` + лимит → `FAILED`/DLQ.
- Индекс: частичный `on job (id) where status in ('NEW','IN_PROGRESS')`.
- Альтернатива «держать блокировку на время обработки» (в той же транзакции) проще: падение = откат = задача свободна. Но она держит соединение и транзакцию долго.
- `SKIP LOCKED` выдаёт **несогласованное** представление данных — подходит для очередей, не для отчётов.

### 21. Дедлок

**Коротко**

Дедлок — две транзакции держат по строке и ждут строку друг друга. PostgreSQL сам находит такую ситуацию и откатывает одну из транзакций.

**На пальцах**

Два человека в дверях: каждый держит свою дверь и ждёт, пока другой отпустит свою. Охранник (база) через секунду говорит одному: «отойди», и второй проходит.

**Как это работает**

1. T1 держит строку 1, ждёт строку 2.
2. T2 держит строку 2, ждёт строку 1.
3. После ожидания `deadlock_timeout` (по умолчанию 1 с) PostgreSQL запускает проверку графа ожиданий.
4. Он **откатывает одну** из транзакций: `ERROR: deadlock detected` (SQLSTATE `40P01`).
5. Spring переводит это в `CannotAcquireLockException`/`DeadlockLoserDataAccessException`. Вторая транзакция продолжает.

**Что сказать на собесе / глубже**

Предотвращение:

- единый порядок блокировок: обновлять по возрастанию id — `... where id in (1,2) order by id for update`;
- короткие транзакции;
- ретрай транзакции при `40P01`;
- мониторинг: `log_lock_waits = on` и `pg_stat_database.deadlocks`.

### 22. Пагинация

**Коротко**

`OFFSET` на больших номерах страниц медленный: база читает и выбрасывает все пропущенные строки. Keyset-пагинация берёт «следующие строки после последней показанной» и работает одинаково быстро на любой странице.

**На пальцах**

OFFSET — «пролистай 100 000 страниц и покажи следующие 20». Keyset — «я остановился на странице с закладкой, покажи 20 после неё».

**Как это работает**

`OFFSET 100000`:

- БД всё равно читает и отбрасывает 100 000 строк (индекс помогает только упорядочить);
- стоимость растёт с номером страницы;
- плюс при вставках между запросами строки «съезжают»: дубли и пропуски на страницах.

Keyset (seek):
```sql
select * from booking
where (created_at, id) < (:last_created_at, :last_id)   -- кортежное сравнение
order by created_at desc, id desc
limit 20;
-- индекс: (created_at desc, id desc) или (created_at, id)
```
`id` — тай-брейкер для одинаковых `created_at`. Стоимость постоянная для любой «страницы».

**Что сказать на собесе / глубже**

Ограничения keyset:

- нельзя перейти на произвольную страницу N — только «следующая/предыдущая» (курсор);
- сложнее при динамической сортировке по разным полям;
- курсор — непрозрачный токен в API (`?cursor=base64(...)`).

### 23. UPSERT

**Коротко**

UPSERT — «вставь, а если такая строка уже есть — обнови». В PostgreSQL это `INSERT ... ON CONFLICT`, и это одна атомарная команда без гонок.

**На пальцах**

Счётчик посещений страницы: если страница уже есть в журнале, прибавляем 1, если нет — записываем новую строку с 1. Всё за одно действие.

**Как это работает**

```sql
insert into page_views(page_id, views) values (:id, 1)
on conflict (page_id) do update set views = page_views.views + excluded.views
returning views;
```
1. `excluded` — строка, которую пытались вставить.
2. Конфликт по уникальному индексу обрабатывается внутри одной команды с блокировкой строки.
3. Нет гонки «двое не нашли строку и оба вставили» (вторая получила бы `duplicate key`) и нет lost update.

**Что сказать на собесе / глубже**

- `DO NOTHING` — пропустить. `RETURNING` в этом случае **не вернёт** строку (0 строк) — удобно как признак дубля (блок 5, задача 9).
- Если нужен id существующей строки — `DO UPDATE SET col = excluded.col` (лишняя запись) или дополнительный SELECT.
- Ограничения:
    - нужен уникальный индекс/ограничение на `conflict_target`;
    - одна команда не может обновить одну строку дважды: `ON CONFLICT DO UPDATE command cannot affect row a second time` при дублях во входном батче.

### 24. Advisory locks

**Коротко**

Advisory lock — блокировка на произвольном числе, смысл которой задаёт само приложение. База не связывает её с таблицами.

**На пальцах**

Это как договориться: «кто взял ключ номер 42, тот выполняет ночную задачу». Ключ ни к чему не привязан, но все соблюдают договорённость.

**Как это работает**

- Блокировки на произвольном числе (`bigint` или паре int).
- `pg_advisory_lock(k)` — сессионная: держится до `pg_advisory_unlock` или конца **сессии**.
- `pg_advisory_xact_lock(k)` — до конца транзакции, освобождается автоматически, безопаснее.
- `pg_try_advisory_lock` — не ждать.

Применение:

- «только один инстанс выполняет джобу»: `select pg_try_advisory_xact_lock(hashtext('nightly-report'))`. ShedLock — альтернатива через таблицу;
- сериализация операций по бизнес-ключу (`hashtext('user:' || id)`).

**Что сказать на собесе / глубже**

Подвохи:

- сессионный лок в пуле соединений «прилипает» к соединению, которое вернулось в пул (утечка лока);
- PgBouncer в **transaction mode** — сессионные локи вообще нельзя использовать: следующая транзакция может быть на другом серверном соединении. Только `xact`-варианты;
- коллизии хэшей ключей.

### 25. Ограничения для бронирований

**Коротко**

База сама может запретить двойное бронирование: частичный уникальный индекс не даст двум активным броням занять одно место. Для мест, занятых на части маршрута, нужно ограничение на пересечение интервалов.

**На пальцах**

Правило в журнале: «одно место — одна активная запись». Даже если программа ошибётся, журнал не примет вторую запись. Если место можно продавать на разные участки пути, правило сложнее: записи не должны пересекаться по участкам.

**Как это работает**

Простой вариант (место на весь рейс):
```sql
create table booking (
  id bigint generated always as identity primary key,
  trip_id bigint not null references trip(id),
  seat_no int not null,
  status text not null check (status in ('HELD','PAID','CANCELLED','EXPIRED')),
  order_id bigint not null,
  held_until timestamptz
);
create unique index ux_booking_active_seat
  on booking (trip_id, seat_no)
  where status in ('HELD','PAID');
```
1. Частичный уникальный индекс: два активных бронирования одного места невозможны физически, а отменённые не мешают.
2. Вставка проигравшего — `unique_violation` → «место занято» (или `ON CONFLICT DO NOTHING`).

Участки маршрута: место занято на интервале станций `[from_idx, to_idx)`. Нужна проверка **пересечения интервалов** — exclusion constraint:
```sql
create extension if not exists btree_gist;
alter table booking add column stops int4range not null;  -- например '[0,3)'
alter table booking add constraint no_overlap
  exclude using gist (trip_id with =, seat_no with =, stops with &&)
  where (status in ('HELD','PAID'));
```

**Что сказать на собесе / глубже**

БД гарантирует отсутствие пересекающихся активных броней. Минск→Орша `[0,2)` и Орша→Москва `[2,5)` не пересекаются — обе разрешены. Это сильный ответ на system design собеседовании (блок 13).

### 26. «Тормозит в проде»

**Коротко**

Сначала нужно посмотреть реальный план запроса на проде и статистику. Потом выяснить, в чём причина: другой план, смена плана prepared statement или ожидания (блокировки, пул, IO).

**На пальцах**

Если машина едет медленно, сначала смотрят приборы, а не сразу меняют двигатель. Может, дело не в моторе, а в пробке впереди.

**Как это работает**

1. Первое — **фактический план** на проде (`EXPLAIN (ANALYZE, BUFFERS)` на реплике или `auto_explain`) и `pg_stat_statements` (среднее и максимальное время, число вызовов).
2. План другой. Возможные причины:
    - другие объёмы и распределение данных;
    - устаревшая статистика (`ANALYZE`; `n_mod_since_analyze`);
    - другие настройки (`work_mem`, `random_page_cost`);
    - нет индекса: миграцию не применили или индекс INVALID после неудачного `CONCURRENTLY`;
    - коррелированные колонки (расширенная статистика `CREATE STATISTICS`).
3. Первые 5 вызовов быстрые, потом медленные — **prepared statements**:
    - после 5 выполнений PostgreSQL может перейти с custom plan на **generic plan**, который не учитывает конкретные значения параметров;
    - при перекошенных данных (`status = 'PENDING'` 2% против `'DONE'` 98%) generic plan плох;
    - лечение: `plan_cache_mode = force_custom_plan` для роли/сессии, переписать запрос;
    - PgJDBC по умолчанию переходит на серверные prepared statements после `prepareThreshold=5`.
4. План нормальный, но иногда медленно:
    - **ожидание блокировок** (`pg_stat_activity.wait_event_type = 'Lock'`, `pg_locks`, `pg_blocking_pids()`);
    - исчерпание пула соединений на стороне приложения (время ожидания соединения в Hikari-метриках);
    - bloat, холодный кэш/IO, checkpoint-шторм, autovacuum, конкуренция за CPU.

**Что сказать на собесе / глубже**

Нужно смотреть метрики времени ожидания, а не только время запроса.

### 27. Долгие транзакции

**Коротко**

Долгая открытая транзакция не даёт VACUUM удалять старые версии строк во всей базе. Таблицы раздуваются, запросы замедляются.

**На пальцах**

Уборщик не может выбросить старые газеты, пока в читальном зале сидит хоть один человек, который начал читать до их замены. Если кто-то сидит часами, газеты копятся.

**Как это работает**

1. Открытая транзакция держит **горизонт видимости** (`xmin`).
2. VACUUM не может удалить мёртвые версии строк, созданные после её начала, во **всей** БД.
3. Итог: bloat всех активно обновляемых таблиц, деградация индексов и index-only scan.
4. Плюс удерживаемые блокировки (если транзакция что-то меняла) и занятое соединение.

Найти:
`select pid, state, xact_start, now()-xact_start, query from pg_stat_activity where state like 'idle in transaction%' order by xact_start;`

**Что сказать на собесе / глубже**

Защита:

- `idle_in_transaction_session_timeout`, `statement_timeout`, `transaction_timeout` (PG 17);
- короткие транзакции в коде, без внешних вызовов внутри (блок 5, задача 21);
- мониторинг возраста самой старой транзакции.

Так же держат горизонт реплики с `hot_standby_feedback` и забытые слоты репликации (например, после отключённого Debezium).

**Wraparound** (зацикливание счётчика транзакций):

- id транзакций 32-битные; VACUUM «замораживает» старые строки (freeze);
- если он не успевает (долгие транзакции, выключенный autovacuum), при приближении к 2 млрд PostgreSQL сначала предупреждает;
- затем перестаёт выдавать новые xid, и запись становится невозможной до VACUUM — это авария.

### 28. MariaDB/MySQL vs PostgreSQL

**Коротко**

Одинаковое название уровня изоляции не значит одинаковое поведение. В MySQL/InnoDB на REPEATABLE READ сценарий бронирования может молча потерять обновление, а в PostgreSQL на том же уровне будет ошибка.

**На пальцах**

Две компании называют тариф «стандарт», но условия у них разные. Прежде чем сравнивать, нужно прочитать условия каждой.

**Как это работает**

- InnoDB по умолчанию **REPEATABLE READ**, но с особенностью:
    - обычный `SELECT` — consistent (snapshot) read, чтение по снимку;
    - `UPDATE`/`DELETE`/`SELECT ... FOR UPDATE` — **current read**, чтение последней закоммиченной версии.
- В MySQL (и MariaDB ≤ 11.4 по умолчанию) сценарий бронирования: вторая транзакция дождётся блокировки и **обновит** строку, исходя из устаревшего чтения → **lost update молча**. В PostgreSQL на уровне с тем же названием будет ошибка сериализации.
- Gap/next-key locks:
    - на RR InnoDB блокирует не только найденные индексные записи, но и «промежутки» между ними (next-key = запись + gap перед ней) при locking reads и DML с диапазонами;
    - это предотвращает фантомы для блокирующих чтений, но даёт неожиданные ожидания и дедлоки на вставках, особенно без подходящего индекса — блокируется почти вся таблица;
    - на READ COMMITTED gap locks в основном отключены.

**Что сказать на собесе / глубже**

**Свежие MariaDB:**

- переменная `innodb_snapshot_isolation` (появилась в 10.6.18/10.11.8/11.4.2) включена по умолчанию начиная с **11.6.2/11.8 LTS**;
- RR становится настоящей snapshot isolation: изменение строки, изменённой после снимка, даёт `ERROR 1020 Record has changed since last read ... try restarting transaction`;
- InnoDB откатывает **всю** транзакцию (как при дедлоке);
- значит, при обновлении до 11.8 код, не умеющий ретраить транзакции, начнёт падать, а последующие команды пойдут в autocommit — частичные записи!
- MySQL такой переменной не имеет.

Вывод для собеседования: поведение изоляции — свойство конкретной СУБД и версии. Переносимые решения — атомарный условный UPDATE, `SELECT ... FOR UPDATE`, уникальные ограничения и ретраи.

### 29. Клиенты с не больше чем 5 счетами

**Коротко**

`LEFT JOIN` и `HAVING count(a.id) <= 5`. `count(*)` для клиента без счетов даст 1, а не 0. `INNER JOIN` такого клиента выкинет.

**На пальцах**

Список всех клиентов, и к каждому — его счета, если они есть. У Ann счетов нет, но строка клиента остаётся, а число счетов в ней — ноль, потому что считаем номера счетов, а не строки результата.

**Как это работает**

```sql
select c.id as client_id, c.name, count(a.id) as accounts
from bank_client c
left join bank_account a on a.client_id = c.id
group by c.id, c.name
having count(a.id) <= 5
order by c.id;
```

1. `LEFT JOIN` оставляет Ann с `a.id = NULL`.
2. `count(a.id)` пропускает NULL → 0. `count(*)` посчитал бы единственную строку-заглушку → 1.
3. Cid с 6 счетами отсекается в `HAVING`.
4. Ответ: Ann 0, Bob 2, Dee 5.

**Что сказать на собесе**

Та же ловушка, что «клиенты без заказов» и «сеансы со свободными местами»: пустая группа жива только пока соединение левое, а агрегат смотрит в столбец правой таблицы, а не в `*`.

### 30. Вторая зарплата

**Коротко**

`dense_rank()` по убыванию зарплаты среди `salary IS NOT NULL` и фильтр `rnk = 2`. Либо `DISTINCT` + `ORDER BY salary DESC` + `OFFSET 1 LIMIT 1`, тоже без NULL.

**На пальцах**

Выкидываем пустые зарплаты, схлопываем одинаковые суммы в одну ступеньку и берём вторую сверху. 300 — первая, два человека с 200 — всё ещё вторая ступенька, не третья.

**Как это работает**

```sql
select distinct salary
from (
    select salary, dense_rank() over (order by salary desc) as rnk
    from salary_employee
    where salary is not null
) ranked
where rnk = 2;
```

В PostgreSQL `ORDER BY salary DESC` по умолчанию ставит NULL первыми. Наивный `OFFSET 1` без фильтра NULL вернёт 300, то есть максимум, а не второе место.

Три способа, которые ждут на собеседовании: `dense_rank`, `OFFSET 1` после `DISTINCT` и отфильтрованных NULL, подзапрос `max(salary)` где `salary < (select max(salary) ...)`.

**Что сказать на собесе**

`rank()` при ничьей делает дырку: две первых зарплаты дадут следующему ранг 3, и «ранг = 2» окажется пустым. Для «вторая сумма» нужен `dense_rank` или `DISTINCT`.

### 31. Нарастающий остаток

**Коротко**

`sum(amount) over (partition by account_id order by id rows between unbounded preceding and current row)`.

**На пальцах**

По каждому счёту идём по проводкам сверху вниз и тащим сумму «всё, что уже было, плюс эта строка». Строки не схлопываются: остаток написан на каждой проводке.

**Как это работает**

Рамка по умолчанию у окна с `ORDER BY` — `RANGE`, не `ROWS`. `RANGE` включает все строки с тем же ключом сортировки. Если два `id` когда-нибудь совпадут, остаток прыгнет у обеих. `ROWS` считает физические строки.

Порядок внутри счёта фиксируйте тем же ключом, что и `ORDER BY` снаружи (`account_id, id`), иначе тест и глаз увидят разный порядок.

**Что сказать на собесе**

Оконная функция не фильтруется в `WHERE` того же уровня. «Остаток стал отрицательным» — внешний запрос вокруг этого.

### 32. Топ-2 в отделе

**Коротко**

`row_number() over (partition by dept order by salary desc, id)` и внешний фильтр `rn <= 2`.

**На пальцах**

В каждом отделе нумеруем людей: сначала у кого зарплата больше, при равенстве — у кого id меньше. Оставляем номера 1 и 2.

**Как это работает**

`row_number` обязателен, если ничья должна дать ровно две строки, а не «всех с зарплатой не хуже второй». `rank` при двух одинаковых максимумах отдаст двум людям ранг 1 и никому ранг 2.

Группировать людей по имени отдела нельзя, если имена отделов когда-нибудь совпадут у разных сущностей: ключ группы — id отдела. Здесь отдел уже строка-ключ, а людей различает `id`.

**Что сказать на собесе**

Оконную функцию нельзя положить в `WHERE` того же `SELECT`. Номер считают во внутреннем запросе, отрезают снаружи.

### 33. Сеансы со свободными местами

**Коротко**

`LEFT JOIN` билетов, `capacity - count(t.id) > 0`. Сеанс без билетов даёт `count = 0` и все места свободны. `count(*)` снова посчитал бы заглушку.

**На пальцах**

Зал на 5 мест и ни одного билета — свободно 5, а не «сеанса не было». Зал, где билетов ровно по числу мест, в ответ не входит.

**Как это работает**

```sql
select s.id as session_id, s.title, s.capacity - count(t.id) as free_seats
from movie_session s
left join movie_ticket t on t.session_id = s.id
group by s.id, s.title, s.capacity
having s.capacity - count(t.id) > 0
order by s.id;
```

`capacity` в `GROUP BY`, потому что он в `SELECT` и не внутри агрегата. В сиде сеанс B продан полностью и пропадает, сеанс C без билетов остаётся с 5 свободными.

**Что сказать на собесе**

Условие «только оплаченные билеты» кладут в `ON`, не в `WHERE`. `WHERE t.status = 'PAID'` после левого соединения выкинет сеансы без оплаченных билетов.

### 34. Дубликаты почты

**Коротко**

`GROUP BY email HAVING count(*) > 1`.

**На пальцах**

Сложили одинаковые адреса в стопки. Стопка из одной открытки — не дубликат. В ответ идёт адрес и высота стопки.

**Как это работает**

`WHERE count(*) > 1` не скомпилируется: `WHERE` раньше группировки. Фильтр групп — `HAVING`.

`count(*)` здесь уместен: каждая строка — одно написание адреса, NULL в email был бы отдельной группой, но в сиде пустых адресов нет.

**Что сказать на собесе**

Если просят сами строки-дубликаты, а не агрегат, поверх группировки делают `JOIN` обратно к таблице или `count(*) over (partition by email)` и фильтр снаружи.

### 35. Острова дней

**Коротко**

Вычесть из даты номер строки внутри пользователя. У непрерывных дней эта разница постоянна. Группировка по ней даёт остров.

**На пальцах**

Дни 1, 2, 3 января идут подряд, их «дата минус порядковый номер» одна и та же. 5 января уже отстаёт на лишний день, константа другая — новый остров.

**Как это работает**

```sql
with marked as (
    select user_id, day,
           day - (row_number() over (partition by user_id order by day))::int as grp
    from login_day
)
select user_id, min(day) as start_day, max(day) as end_day, count(*) as days
from marked
group by user_id, grp
order by user_id, start_day;
```

В PostgreSQL из `date` можно вычесть `integer`. `row_number()` имеет тип `bigint`, поэтому явное приведение. Пользователь 1 даёт острова 1–3 января (3 дня) и 5–6 января (2 дня).

**Что сказать на собесе**

Тот же приём на целых числах: `value - row_number()`. На временных метках с дыркой «больше суток», а не «календарный день», сравнивают `lag(day)` и начинают новую группу флагом, потом `sum(flag) over (...)`.

### 36. Покупатели без заказов

**Коротко**

`NOT EXISTS`. `NOT IN` по столбцу, в котором есть NULL, не возвращает ни одной строки.

**На пальцах**

«Нет ни одного заказа этого клиента» — вопрос к существованию. `NOT IN (1, NULL)` в SQL не бывает истиной: сравнение с NULL неизвестно, и всё условие разваливается.

**Как это работает**

```sql
select c.id as client_id, c.name
from shop_customer c
where not exists (
    select 1 from shop_order o where o.client_id = c.id
)
order by c.id;
```

В сиде заказ с `client_id IS NULL`. `WHERE c.id NOT IN (SELECT client_id FROM shop_order)` даёт пустой набор, хотя Bob и Cid заказов не имеют. `NOT EXISTS` сравнивает равенство и NULL ему не мешает: `NULL = 2` не истинно, строка просто не находится.

Анти-соединение ещё пишут как `LEFT JOIN ... WHERE o.id IS NULL`. Это тот же смысл, если в `ON` нет лишних условий.

**Что сказать на собесе**

`NOT IN` безопасен только если подзапрос объявлен `NOT NULL` или внутри стоит `WHERE client_id IS NOT NULL`. На ревью проще запретить `NOT IN` по подзапросу и оставить `NOT EXISTS`.
