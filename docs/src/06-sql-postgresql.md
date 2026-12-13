# Блок 6. SQL и PostgreSQL

> **Цель блока:** писать корректные запросы (JOIN, NULL, группировки, оконные функции), понимать индексы и планы выполнения, а главное — MVCC, уровни изоляции, аномалии и блокировки в PostgreSQL так, чтобы уверенно объяснять конкурентное поведение.
>
> **Нужно для вакансий Novera:** все вакансии (PostgreSQL указан везде), особенно Java Backend Developer и Java / AI Engineer (pgvector, гибридный поиск — блок 14).
>
> **Время:** 90 минут. **Приоритет:** P1.
>
> **Слабое место из мок-интервью:** называть аномалии точно и знать, какой уровень изоляции какую аномалию предотвращает в **PostgreSQL** (а не «по стандарту»). Задачи 16–21 и 28 — обязательны. Все запросы и поведение проверены на PostgreSQL 17.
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

## Уровень 1 — база

### 1. [Код] LEFT JOIN и WHERE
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
```sql
select count(*), count(discount), avg(discount), sum(discount) from ticket;  -- (1)
select count(*) from ticket where discount <> 10;                             -- (2)
select count(*) from ticket where id not in (select discount from ticket);    -- (3)
select count(*) from ticket t
 where not exists (select 1 from ticket x where x.discount = t.id);           -- (4)
```
Что вернёт каждый запрос?

### 3. [Код] WHERE vs HAVING
Напишите запрос: пользователи, у которых больше 1 заказа в статусе `NEW` или `PAID`, с суммой заказов. Объясните разницу между `WHERE` и `HAVING`. Можно ли в `WHERE` использовать алиас из `SELECT`?

### 4. [Открытый] Логический порядок выполнения SELECT
В каком логическом порядке выполняются `FROM/JOIN`, `WHERE`, `GROUP BY`, `HAVING`, оконные функции, `SELECT`, `DISTINCT`, `ORDER BY`, `LIMIT`? Почему оконную функцию нельзя использовать в `WHERE`?

### 5. [Код] Поиск дубликатов
В таблице `ticket_import(id, external_id, payload, created_at)` из-за бага появились дубли по `external_id`. Напишите (а) запрос, находящий дубли; (б) запрос, удаляющий все дубли, кроме самой ранней записи; (в) как не допустить этого впредь.

### 6. [Тест] Ключи и индексы в PostgreSQL
Какие утверждения верны?
- A) `PRIMARY KEY` автоматически создаёт уникальный B-tree индекс.
- B) `FOREIGN KEY` автоматически создаёт индекс на ссылающемся столбце.
- C) `UNIQUE`-ограничение допускает несколько строк с `NULL` в этом столбце (по умолчанию).
- D) Индекс всегда ускоряет запрос.
- E) Каждый индекс замедляет INSERT/UPDATE/DELETE.

## Уровень 2 — middle

### 7. [Код] Оконные функции: топ-N в группе
Найдите 2 самых дорогих билета на каждом маршруте. Что вернут `row_number()`, `rank()`, `dense_rank()` для маршрута MSQ-MOW (цены 100, 100, 80)? Какую функцию выбрать, если «при равенстве цен показать все»?

### 8. [Код] Нарастающий итог и LAG
Выручка по дням, нарастающий итог и разница с предыдущим днём одним запросом.

### 9. [Код] Ловушка рамки окна
```sql
select id, price,
       last_value(price) over (order by price) as lv
from ticket order by price, id;
```
Ожидали в `lv` максимальную цену (100) во всех строках. Что получится на самом деле и почему? Как исправить?

### 10. [Открытый] B-tree
Как устроен B-tree индекс? Какие операции он поддерживает? Для составного индекса `(status, created_at)` — какие запросы его используют эффективно? Почему важен порядок колонок? Что изменилось в PostgreSQL 18?

### 11. [Тест] Будет ли использован индекс
Есть индексы: `idx1 (status, created_at)`, `idx2 (email)`, PK `(id)`. Какие условия **могут** эффективно использовать индекс?
- A) `where status = 'PENDING' and created_at > now() - interval '1 day'`
- B) `where created_at > now() - interval '1 day'`
- C) `where lower(email) = 'a@b.by'`
- D) `where status = 'PENDING' order by created_at desc limit 20`
- E) `where id + 1 = 100`
- F) `where email like 'ivan%'` (база с collation `en_US.UTF-8`)

### 12. [Открытый] Типы индексов
Когда использовать Hash, GIN, GiST, BRIN? Какой индекс для: поиска по `jsonb` (`payload @> '{"type":"refund"}'`), полнотекстового поиска, `LIKE '%ivan%'`, таблицы логов на 2 млрд строк с фильтром по времени, векторного поиска (pgvector)?

### 13. [Код] Чтение EXPLAIN ANALYZE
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
Что такое partial index, covering index (`INCLUDE`), expression index? Что такое index-only scan и при чём тут visibility map и VACUUM?

### 15. [Открытый] MVCC в PostgreSQL
Как PostgreSQL хранит версии строк? Что такое `xmin`/`xmax`, снимок (snapshot)? Что физически происходит при UPDATE и DELETE? Зачем VACUUM, что такое bloat и HOT-update? Почему «читатели не блокируют писателей»?

### 16. [Тест] Изоляция в PostgreSQL (слабое место)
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
Для каждого сценария назовите аномалию точно:
1. T1 читает баланс = 100. T2 меняет на 50 и коммитит. T1 в той же транзакции снова читает — 50.
2. T1 считает `count(*)` бронирований поезда = 10. T2 вставляет бронирование и коммитит. T1 повторяет `count(*)` — 11.
3. T1 и T2 читают остаток мест = 5, каждая записывает `5 - 1 = 4`. Итог 4 вместо 3.
4. Правило: «хотя бы один врач на дежурстве». Дежурят двое. T1 и T2 одновременно проверяют `count(on_call) = 2` и снимают каждый **себя**. Итог — никого.
5. T1 читает строку, изменённую T2, которая потом откатилась.

### 18. [Код] Write skew на REPEATABLE READ и SERIALIZABLE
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
Чем отличаются `FOR UPDATE`, `FOR NO KEY UPDATE`, `FOR SHARE`, `FOR KEY SHARE`? Какую блокировку берёт обычный `UPDATE`? Почему вставка в дочернюю таблицу с FK может ждать? Какие операции DDL опасны на живой таблице и как делать миграции без простоя?

### 20. [Код] Очередь задач на SKIP LOCKED
Таблица `job(id, status, payload, attempts, locked_until)`. Несколько инстансов сервиса должны разбирать задачи без дублей и без ожидания друг друга. Напишите запрос захвата пачки. Почему простого `FOR UPDATE` недостаточно? Что будет, если воркер упал посередине?

### 21. [Код] Дедлок
```sql
-- T1                                   -- T2
begin;                                  begin;
update acc set bal=bal-1 where id=1;    update acc set bal=bal-1 where id=2;
update acc set bal=bal+1 where id=2;    update acc set bal=bal+1 where id=1;
```
Что сделает PostgreSQL, через какое время, что получит приложение? Как предотвратить?

## Уровень 3 — глубина

### 22. [Код] Пагинация OFFSET vs keyset
Почему `ORDER BY created_at LIMIT 20 OFFSET 100000` медленный? Напишите keyset-пагинацию (с учётом одинаковых `created_at`). Какие у неё ограничения?

### 23. [Код] UPSERT
Напишите атомарный счётчик просмотров `page_views(page_id PK, views)` через `INSERT ... ON CONFLICT`. Чем отличается `DO NOTHING` от `DO UPDATE`? Что вернёт `RETURNING` при `DO NOTHING` в случае конфликта? Почему UPSERT безопаснее, чем «SELECT, потом INSERT или UPDATE»?

### 24. [Открытый] Advisory locks
Что такое advisory locks? Чем `pg_advisory_lock` отличается от `pg_advisory_xact_lock`? Пример применения (например, «только один инстанс запускает ночную джобу»). Какие подводные камни с пулом соединений (PgBouncer в transaction mode)?

### 25. [Дизайн] Ограничения целостности для бронирований
Спроектируйте таблицы для продажи мест в поезде так, чтобы **БД сама** не позволила продать одно место дважды на один рейс, при этом отменённые брони не мешали. А если место продаётся на участки маршрута (Минск→Орша и Орша→Москва — одно место)?

### 26. [Дожим] «Запрос тормозит в проде»
«Локально 5 мс, в проде 5 с» → «Что проверите первым?» → «План другой — почему?» → «Первые 5 вызовов быстрые, потом медленные — что это?» → «План нормальный, но всё равно медленно иногда?»

### 27. [Открытый] Долгие транзакции и VACUUM
Почему транзакция, «висящая» в состоянии `idle in transaction` час, вредит всей базе, даже если ничего не блокирует? Как найти такие сессии и защититься? Что такое transaction ID wraparound?

### 28. [Дожим] MariaDB/MySQL vs PostgreSQL
У вас есть опыт с MariaDB. «Сценарий lost update с бронированием из блока 5 запустили на InnoDB с уровнем по умолчанию — что будет?» → «Чем REPEATABLE READ в InnoDB отличается от PostgreSQL?» → «Что такое gap locks и next-key locks?» → «Что поменялось в свежих версиях MariaDB?»

---

## Ответы и разбор {: .answers}

### 1. LEFT JOIN и WHERE
(A) — **1 строка** (`Ann | 10`); (B) — **3 строки** (`Ann | 10`, `Bob | NULL`, `Cid | NULL`). В (A) `WHERE` применяется после соединения: для Bob и Cid `o.status` = NULL → `NULL = 'PAID'` → не TRUE → строки отброшены, LEFT JOIN фактически превратился во внутренний. В (B) условие — часть соединения: не подошедшие заказы не присоединяются, но пользователь остаётся. Для задачи верен **(B)**. Правило: фильтры по правой таблице LEFT JOIN — в `ON`; в `WHERE` — только `o.id IS NULL` (поиск «пользователей без заказов» — anti-join).

### 2. NULL-семантика
1. `6 | 2 | 7.5 | 15` — `count(*)` считает строки, `count(col)`/`avg`/`sum` игнорируют NULL (avg = 15/2, а не 15/6!).
2. `1` — для строк с `discount = NULL` выражение `NULL <> 10` = NULL → не попадают. Только строка с 5. Правильно для «не равно 10, включая NULL»: `discount is distinct from 10`.
3. **`0`** — `NOT IN` со списком, содержащим NULL: `id NOT IN (10, NULL, 5, ...)` = `id <> 10 AND id <> NULL AND ...` → никогда не TRUE. Классическая ловушка.
4. `5` — `NOT EXISTS` корректно работает с NULL (исключена только строка id=5, т.к. есть discount = 5). Правило: вместо `NOT IN (подзапрос)` — `NOT EXISTS`.

### 3. WHERE vs HAVING
```sql
select u.id, u.name, count(*) as cnt, sum(o.amount) as total
from users u
join orders o on o.user_id = u.id
where o.status in ('NEW', 'PAID')      -- фильтр строк ДО группировки
group by u.id, u.name
having count(*) > 1;                   -- фильтр групп ПОСЛЕ агрегации
```
(Вернёт Ann: 2 заказа, 150.) `WHERE` не видит агрегатов, `HAVING` — фильтр по группам. Условия по строкам лучше в `WHERE` — меньше данных в агрегацию. Алиас из `SELECT` в `WHERE` нельзя (вычисляется позже); PostgreSQL разрешает алиасы в `ORDER BY` и `GROUP BY`, но не в `HAVING`/`WHERE`. В PostgreSQL можно `group by u.id` без `u.name`, если `id` — PK (функциональная зависимость).

### 4. Порядок выполнения
`FROM/JOIN → WHERE → GROUP BY → агрегаты → HAVING → оконные функции → SELECT (выражения) → DISTINCT → ORDER BY → LIMIT/OFFSET`. Оконные функции вычисляются после `WHERE`/`HAVING`, поэтому фильтр по `row_number()` делают во внешнем запросе/CTE (`where rn <= 2`). (Оптимизатор может менять физический порядок, логическая семантика остаётся.)

### 5. Дубликаты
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
И вставка через `INSERT ... ON CONFLICT (external_id) DO NOTHING` — идемпотентный импорт. `order by created_at, id` — тай-брейкер для детерминизма. `CONCURRENTLY` — не блокировать запись (нельзя внутри транзакции; при ошибке остаётся INVALID-индекс, который надо удалить).

### 6. Ключи и индексы
Верно: **A, C, E**. B — **нет**: в PostgreSQL индекс на FK-столбце не создаётся автоматически. Без него `DELETE` родителя и `JOIN` по FK делают seq scan дочерней таблицы (и держат блокировки дольше). Почти всегда стоит создать вручную. C — по умолчанию NULL ≠ NULL; в PostgreSQL 15+ есть `UNIQUE NULLS NOT DISTINCT`. D — нет: на малых таблицах или при низкой селективности seq scan дешевле; лишний индекс — оверхед.

### 7. Топ-N в группе
```sql
select route, id, price from (
  select t.*, row_number() over (partition by route order by price desc, id) as rn
  from ticket t
) x where rn <= 2;
```
Для MSQ-MOW (100, 100, 80): `row_number` → 1, 2, 3; `rank` → 1, 1, 3 (пропуск); `dense_rank` → 1, 1, 2. «Топ-2 строки» → `row_number` (ровно 2, с тай-брейкером для детерминизма). «Все с ценами в топ-2 значениях» → `dense_rank() <= 2` (вернёт 100, 100, 80); «все, кто в первых двух местах с учётом равенства» → `rank() <= 2` (100, 100). Альтернатива на больших данных при индексе `(route, price desc)` — `LATERAL (... order by price desc limit 2)` по списку маршрутов.

### 8. Нарастающий итог
```sql
select sold_on,
       sum(price) as revenue,
       sum(sum(price)) over (order by sold_on) as cumulative,
       sum(price) - lag(sum(price)) over (order by sold_on) as diff_prev_day
from ticket
group by sold_on
order by sold_on;
```
Результат: `12-01: 200, 200, NULL`; `12-02: 130, 330, -70`; `12-03: 80, 410, -50`. Оконные функции работают поверх результата группировки, поэтому `sum(sum(price))` легален. Дожим: дни без продаж выпадут — нужен `generate_series` календаря и `LEFT JOIN`.

### 9. Рамка окна
Результат: `lv` равен цене **текущей строки** (с учётом «пиров»): 40, 40, 50, 80, 100, 100. При наличии `ORDER BY` рамка по умолчанию — `RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW`, то есть «последнее значение» — это текущая строка (и равные ей по ключу сортировки). Исправление: `last_value(price) over (order by price rows between unbounded preceding and unbounded following)` или проще `max(price) over ()` / `first_value(price) over (order by price desc)`. Та же рамка делает `sum() over (order by ...)` нарастающим итогом — это фича, а не баг.

### 10. B-tree
Сбалансированное дерево страниц (8 КБ): внутренние страницы содержат ключи-разделители, листья — отсортированные ключи и ссылки (TID) на строки в куче; листья связаны в двусвязный список → эффективны диапазоны и сортировка в обе стороны. Глубина — обычно 3–4 уровня даже для сотен миллионов строк. Поддерживает `=, <, <=, >, >=, BETWEEN, IN, IS NULL`, `LIKE 'abc%'` (при C-collation или `text_pattern_ops`), `ORDER BY` без сортировки, `min/max`.
Составной `(status, created_at)`: данные отсортированы сначала по `status`, внутри — по `created_at`. Эффективно: `status = ?`; `status = ? AND created_at > ?`; `status = ? ORDER BY created_at LIMIT n` (без сортировки). Неэффективно: только `created_at > ?` — значения разбросаны по всем статусам. Правило: равенства — первыми, диапазон — последним; первой — колонка, по которой чаще фильтруют.
PostgreSQL 18 добавил **skip scan** для B-tree: запрос без условия на первую колонку может использовать индекс, «перепрыгивая» по её различным значениям — выгодно, когда у первой колонки мало различных значений (как у `status`). Но на это не стоит рассчитывать как на замену правильному индексу.

### 11. Будет ли использован индекс
**A, D** — да (`idx1`; D — ещё и без сортировки, scan backward). **B** — по `idx1` неэффективно (до PG 18; в 18 возможен skip scan, т.к. статусов мало). **C** — нет: индекс по `email`, а условие по выражению `lower(email)` → нужен `create index on users (lower(email))`. **E** — нет: выражение над колонкой; пишите `id = 99`. **F** — нет при не-C collation: B-tree по `text` с лингвистической сортировкой не подходит для префиксного `LIKE`; нужен индекс с `text_pattern_ops` (`create index on users (email text_pattern_ops)`) или trigram GIN.

### 12. Типы индексов
- **Hash** — только `=`; с PG 10 WAL-журналируемый и безопасный; редко выигрывает у B-tree (иногда меньше размер для длинных ключей).
- **GIN** (inverted) — «элемент → список строк»: `jsonb` (`@>`, `?`), массивы, полнотекст (`tsvector @@ tsquery`), `pg_trgm` для `LIKE '%ivan%'`/`ILIKE`. Быстрый поиск, медленнее обновление (fastupdate, pending list).
- **GiST** — геометрия, диапазоны (`tstzrange &&`, exclusion constraints), KNN-поиск, тоже полнотекст/trgm (компактнее GIN, но медленнее поиск).
- **BRIN** — хранит min/max на блок страниц; крошечный, идеален для огромных append-only таблиц, где значение коррелирует с физическим порядком (логи по времени).
- **pgvector**: `HNSW` (быстрый и точный приблизительный поиск, дольше строится и больше памяти) или `IVFFlat` (быстрее строится, нужен `lists` и данные до построения) — блок 14.
Ответы: jsonb → GIN (`jsonb_path_ops` для только `@>`); полнотекст → GIN по `tsvector`; `%ivan%` → GIN `gin_trgm_ops`; логи 2 млрд → BRIN по времени (+ партиционирование по месяцам); векторы → HNSW.

### 13. EXPLAIN ANALYZE
Индекса нет: параллельный последовательный проход всего миллиона строк (≈ 8 334 страницы), отброшено 333 309 × 3 строк ради 72 подходящих, затем сортировка и Gather Merge. 29 мс сейчас, но время растёт линейно с таблицей и жрёт CPU/IO под нагрузкой.
Индекс `create index concurrently on booking (status, created_at);` → план:
```
Limit (actual rows=20)
  ->  Index Scan using booking_status_created_at_idx on booking (actual rows=20)
        Index Cond: ((status = 'PENDING') AND (created_at > (now() - '1 day'::interval)))
Execution Time: 0.097 ms
```
Сортировки нет — индекс уже упорядочен, `LIMIT` останавливает скан после 20 строк. Ещё лучше для «очереди» — частичный индекс `on booking (created_at) where status = 'PENDING'` (маленький, т.к. PENDING ~2%).
`EXPLAIN` — только оценка планировщика; `EXPLAIN ANALYZE` **реально выполняет** запрос и показывает фактические строки/время/loops (сравнивайте `rows` оценку и факт — расхождение на порядки = плохая статистика). Для `UPDATE/DELETE` он действительно изменит данные — оборачивайте в `BEGIN; EXPLAIN ANALYZE ...; ROLLBACK;`. Полезно `BUFFERS` (сколько страниц из кэша/с диска).

### 14. Специальные индексы
- **Partial:** `create index on job (created_at) where status = 'NEW'` — индексируются только нужные строки; запрос должен содержать то же условие. Также частичный UNIQUE: `unique (seat_id) where status = 'ACTIVE'`.
- **Covering:** `create index on orders (user_id) include (amount, status)` — нужные колонки лежат в листьях, запрос может обойтись без похода в кучу.
- **Expression:** `create index on users (lower(email))`.
- **Index-only scan:** ответ берётся только из индекса, но MVCC требует проверить видимость версии строки; если страница кучи помечена в **visibility map** как all-visible, проверка пропускается. VM обновляет VACUUM → на часто изменяемых таблицах без VACUUM index-only scan деградирует (`Heap Fetches` в плане).

### 15. MVCC
- Каждая версия строки (tuple) хранит `xmin` — id транзакции, создавшей версию, и `xmax` — id транзакции, удалившей/заменившей её (0, если жива).
- Снимок (snapshot): список «какие транзакции на момент снимка завершены». Версия видна, если `xmin` закоммичен и виден в снимке, а `xmax` — нет.
- **UPDATE = DELETE + INSERT:** старой версии ставится `xmax`, новая версия пишется (часто на ту же страницу). Индексы тоже должны указывать на новую версию — кроме **HOT-update** (Heap-Only Tuple): если не менялись индексированные колонки и на странице есть место, индексы не трогаются (поэтому `fillfactor < 100` для часто обновляемых таблиц и осторожность с лишними индексами).
- DELETE только ставит `xmax`. Мёртвые версии убирает **VACUUM** (autovacuum), когда они не видны ни одной активной транзакции; иначе — **bloat** (раздувание таблиц и индексов, медленные сканы).
- Читатели читают подходящую версию из снимка и не ждут писателей; писатели не ждут читателей. Конфликтуют только писатель-писатель на одной строке (блокировка строки хранится в самом tuple через `xmax`).

### 16. Изоляция в PostgreSQL
| Аномалия | READ COMMITTED | REPEATABLE READ | SERIALIZABLE |
|---|---|---|---|
| Dirty read | нет | нет | нет |
| Non-repeatable read | **да** | нет | нет |
| Phantom read | **да** | **нет** (в PG!) | нет |
| Lost update | **да** (молча) | нет — ошибка `40001` | нет |
| Write skew | да | **да** | нет — ошибка `40001` |

Особенности PostgreSQL относительно стандарта: (1) dirty read невозможен вообще — `READ UNCOMMITTED` ведёт себя как `READ COMMITTED`; (2) REPEATABLE READ реализован как **Snapshot Isolation**: один снимок на всю транзакцию → нет фантомов (стандарт их допускает), при попытке изменить строку, изменённую после снимка параллельной закоммиченной транзакцией, — `ERROR: could not serialize access due to concurrent update`; (3) SERIALIZABLE — **SSI** (Serializable Snapshot Isolation): отслеживает зависимости чтения/записи и откатывает одну из транзакций (`could not serialize access due to read/write dependencies among transactions`). На RR и SERIALIZABLE приложение **обязано** уметь повторять транзакцию.

### 17. Назовите аномалию
1. **Non-repeatable read** — одна транзакция дважды читает одну строку, значения разные.
2. **Phantom read** — повторный запрос по условию возвращает другой **набор** строк.
3. **Lost update** — read-modify-write, одно из обновлений потеряно. (Не путать с 1: там никто ничего не теряет, транзакция просто видит свежие данные.)
4. **Write skew** — обе читают пересекающиеся данные, пишут **разные** строки, инвариант нарушен; ни одна строка не обновлялась дважды, поэтому RR не ловит.
5. **Dirty read** — чтение незакоммиченных данных (в PostgreSQL невозможно).
**Сильный ответ:** «это lost update, на RC в PostgreSQL он произойдёт молча; на RR вторая транзакция упадёт с serialization failure; исправлю атомарным `UPDATE ... SET seats = seats - 1 WHERE seats > 0` или `FOR UPDATE`, и вот компромиссы…».

### 18. Write skew
**REPEATABLE READ:** обе транзакции закоммитятся → `alice = f, bob = f` — никто не дежурит (проверено). Строки разные, конфликта записи нет, снимки согласованы — SI это не ловит.
**SERIALIZABLE:** одна закоммитится, вторая получит `ERROR: could not serialize access due to read/write dependencies among transactions` → ретрай → увидит count = 1 и откажет.
Без SERIALIZABLE: материализовать конфликт — `SELECT ... FROM doctors WHERE on_call FOR UPDATE` (заблокировать **все** строки, участвующие в проверке; T2 будет ждать и затем увидит изменение — на RC; на RR получит ошибку сериализации); блокировать общую «родительскую» строку (`SELECT ... FROM shift WHERE id = ? FOR UPDATE` — смена как точка сериализации); выразить инвариант ограничением (не всегда возможно); advisory lock на ключ смены.

### 19. Блокировки
Строчные (от сильной к слабой): `FOR UPDATE` (удаление/изменение ключа), `FOR NO KEY UPDATE` (обычный `UPDATE`, не меняющий колонки уникальных ключей, берёт именно её), `FOR SHARE` (запрет изменений), `FOR KEY SHARE` (запрет удаления/изменения ключа — берёт проверка FK при вставке в дочернюю таблицу). `KEY SHARE` совместим с `NO KEY UPDATE` — поэтому вставка дочерней строки не конфликтует с обычным обновлением родителя, но ждёт `DELETE`/изменения PK родителя или `SELECT ... FOR UPDATE` по нему.
Табличные: `ACCESS SHARE` (SELECT), `ROW EXCLUSIVE` (DML), ..., `ACCESS EXCLUSIVE` (большинство `ALTER TABLE`, `DROP`, `TRUNCATE`, `VACUUM FULL`) — конфликтует со всем, включая SELECT.
Опасность DDL: `ALTER TABLE` встаёт в очередь за долгим SELECT, а **все** новые запросы встают за ним → сервис «лежит». Безопасные миграции: `SET lock_timeout = '3s'` + ретраи; `CREATE INDEX CONCURRENTLY`; добавление колонки с константным DEFAULT мгновенно с PG 11; `NOT NULL` через `CHECK (...) NOT VALID` + `VALIDATE CONSTRAINT`; FK — `NOT VALID` + `VALIDATE`; переименования — через expand/contract (новая колонка, двойная запись, бэкфилл пачками, переключение, удаление старой).

### 20. SKIP LOCKED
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
(Транзакция короткая: захватили и закоммитили; обработку делаем вне неё, затем `UPDATE ... SET status='DONE'`.) С простым `FOR UPDATE` все воркеры ждали бы блокировок первых строк — по сути последовательная работа; `SKIP LOCKED` пропускает строки, заблокированные другими, — каждый берёт свою пачку. Падение воркера: статус `IN_PROGRESS` с истёкшим `locked_until` подберут снова → задача может выполниться повторно → обработка должна быть **идемпотентной**; `attempts` + лимит → `FAILED`/DLQ. Индекс: частичный `on job (id) where status in ('NEW','IN_PROGRESS')`. Альтернатива «держать блокировку на время обработки» (в той же транзакции) проще (падение = откат = задача свободна), но держит соединение и транзакцию долго. `SKIP LOCKED` выдаёт **несогласованное** представление данных — подходит для очередей, не для отчётов.

### 21. Дедлок
T1 держит строку 1, ждёт 2; T2 держит 2, ждёт 1. PostgreSQL после ожидания `deadlock_timeout` (по умолчанию 1 с) запускает проверку графа ожиданий и **откатывает одну** из транзакций: `ERROR: deadlock detected` (SQLSTATE `40P01`, Spring → `CannotAcquireLockException`/`DeadlockLoserDataAccessException`), вторая продолжает. Предотвращение: единый порядок блокировок (обновлять по возрастанию id: `... where id in (1,2) order by id for update`), короткие транзакции, ретрай транзакции при `40P01`, мониторинг `log_lock_waits = on` и `pg_stat_database.deadlocks`.

### 22. Пагинация
`OFFSET 100000` — БД всё равно читает и отбрасывает 100 000 строк (индекс помогает только упорядочить), стоимость растёт с номером страницы; плюс при вставках между запросами строки «съезжают» (дубли/пропуски на страницах).
Keyset (seek):
```sql
select * from booking
where (created_at, id) < (:last_created_at, :last_id)   -- кортежное сравнение
order by created_at desc, id desc
limit 20;
-- индекс: (created_at desc, id desc) или (created_at, id)
```
`id` — тай-брейкер для одинаковых `created_at`. Стоимость постоянная для любой «страницы». Ограничения: нельзя перейти на произвольную страницу N (только «следующая/предыдущая» — курсор), сложнее при динамической сортировке по разным полям, курсор — непрозрачный токен в API (`?cursor=base64(...)`).

### 23. UPSERT
```sql
insert into page_views(page_id, views) values (:id, 1)
on conflict (page_id) do update set views = page_views.views + excluded.views
returning views;
```
`excluded` — строка, которую пытались вставить. Атомарно: конфликт по уникальному индексу обрабатывается внутри одной команды с блокировкой строки, без гонки «двое не нашли строку и оба вставили» (вторая получила бы `duplicate key`) и без lost update. `DO NOTHING` — пропустить; `RETURNING` в этом случае **не вернёт** строку (0 строк) — удобно как признак дубля (блок 5, задача 9); если нужен id существующей строки — `DO UPDATE SET col = excluded.col` (лишняя запись) или дополнительный SELECT. Ограничение: нужен уникальный индекс/ограничение на `conflict_target`; одна команда не может обновить одну строку дважды (`ON CONFLICT DO UPDATE command cannot affect row a second time` при дублях во входном батче).

### 24. Advisory locks
Блокировки на произвольном числе (`bigint` или паре int), смысл которым задаёт приложение; БД их не связывает с таблицами. `pg_advisory_lock(k)` — сессионная: держится до `pg_advisory_unlock` или конца **сессии**; `pg_advisory_xact_lock(k)` — до конца транзакции (освобождается автоматически, безопаснее). `pg_try_advisory_lock` — не ждать. Применение: «только один инстанс выполняет джобу» (`select pg_try_advisory_xact_lock(hashtext('nightly-report'))`; ShedLock — альтернатива через таблицу), сериализация операций по бизнес-ключу (`hashtext('user:' || id)`). Подвохи: сессионный лок в пуле соединений «прилипает» к соединению, которое вернулось в пул (утечка лока); PgBouncer в **transaction mode** — сессионные локи вообще нельзя (следующая транзакция может быть на другом серверном соединении), только `xact`-варианты; коллизии хэшей ключей.

### 25. Ограничения для бронирований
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
Частичный уникальный индекс: два активных бронирования одного места невозможны физически, отменённые не мешают. Вставка проигравшего — `unique_violation` → «место занято» (или `ON CONFLICT DO NOTHING`).
Участки маршрута: место занято на интервале станций `[from_idx, to_idx)`. Нужна проверка **пересечения интервалов** — exclusion constraint:
```sql
create extension if not exists btree_gist;
alter table booking add column stops int4range not null;  -- например '[0,3)'
alter table booking add constraint no_overlap
  exclude using gist (trip_id with =, seat_no with =, stops with &&)
  where (status in ('HELD','PAID'));
```
БД гарантирует отсутствие пересекающихся активных броней (Минск→Орша `[0,2)` и Орша→Москва `[2,5)` не пересекаются — обе разрешены). Это сильный ответ на system design собеседовании (блок 13).

### 26. «Тормозит в проде»
1. Первое — **фактический план** на проде (`EXPLAIN (ANALYZE, BUFFERS)` на реплике или `auto_explain`) и `pg_stat_statements` (среднее/максимальное время, число вызовов).
2. План другой: другие объёмы и распределение данных, устаревшая статистика (`ANALYZE`; `n_mod_since_analyze`), другие настройки (`work_mem`, `random_page_cost`), нет индекса (миграцию не применили или индекс INVALID после неудачного `CONCURRENTLY`), коррелированные колонки (расширенная статистика `CREATE STATISTICS`).
3. Первые 5 вызовов быстрые, потом медленные: **prepared statements** — после 5 выполнений PostgreSQL может перейти с custom plan на **generic plan** (без учёта конкретных значений параметров); при перекошенных данных (`status = 'PENDING'` 2% vs `'DONE'` 98%) generic plan плох. Лечение: `plan_cache_mode = force_custom_plan` для роли/сессии, переписать запрос. (PgJDBC по умолчанию переходит на серверные prepared statements после `prepareThreshold=5`.)
4. План нормальный, но иногда медленно: **ожидание блокировок** (`pg_stat_activity.wait_event_type = 'Lock'`, `pg_locks`, `pg_blocking_pids()`), исчерпание пула соединений на стороне приложения (время ожидания соединения в Hikari-метриках), bloat, холодный кэш/IO, checkpoint-шторм, autovacuum, конкуренция за CPU. Нужно смотреть метрики времени ожидания, а не только время запроса.

### 27. Долгие транзакции
Открытая транзакция держит **горизонт видимости** (`xmin`): VACUUM не может удалить мёртвые версии строк, созданные после её начала, во **всей** БД → bloat всех активно обновляемых таблиц, деградация индексов и index-only scan. Плюс удерживаемые блокировки (если что-то меняла), занятое соединение. Найти: `select pid, state, xact_start, now()-xact_start, query from pg_stat_activity where state like 'idle in transaction%' order by xact_start;`. Защита: `idle_in_transaction_session_timeout`, `statement_timeout`, `transaction_timeout` (PG 17), короткие транзакции в коде, без внешних вызовов внутри (блок 5, задача 21), мониторинг возраста самой старой транзакции. Также реплики с `hot_standby_feedback` и забытые слоты репликации (например, после отключённого Debezium) держат горизонт так же.
**Wraparound:** id транзакций 32-битные; VACUUM «замораживает» старые строки (freeze). Если не успевает (долгие транзакции, выключенный autovacuum), при приближении к 2 млрд PostgreSQL сначала предупреждает, а затем перестаёт выдавать новые xid (запись невозможна) до VACUUM — авария.

### 28. MariaDB/MySQL vs PostgreSQL
- InnoDB по умолчанию **REPEATABLE READ**, но с особенностью: обычный `SELECT` — consistent (snapshot) read, а `UPDATE`/`DELETE`/`SELECT ... FOR UPDATE` — **current read** последней закоммиченной версии. В MySQL (и MariaDB ≤ 11.4 по умолчанию) сценарий бронирования: вторая транзакция дождётся блокировки и **обновит** строку, исходя из устаревшего чтения → **lost update молча**, хотя уровень называется так же, как в PostgreSQL, где будет ошибка сериализации.
- Gap/next-key locks: на RR InnoDB блокирует не только найденные индексные записи, но и «промежутки» между ними (next-key = запись + gap перед ней) при locking reads и DML с диапазонами → предотвращает фантомы для блокирующих чтений, но даёт неожиданные ожидания и дедлоки на вставках (особенно без подходящего индекса — блокируется почти вся таблица). На READ COMMITTED gap locks в основном отключены.
- **Свежие MariaDB:** переменная `innodb_snapshot_isolation` (появилась в 10.6.18/10.11.8/11.4.2) включена по умолчанию начиная с **11.6.2/11.8 LTS** — RR становится настоящей snapshot isolation: изменение строки, изменённой после снимка, даёт `ERROR 1020 Record has changed since last read ... try restarting transaction`, а InnoDB откатывает **всю** транзакцию (как при дедлоке). Значит, при обновлении до 11.8 код, не умеющий ретраить транзакции, начнёт падать (а последующие команды пойдут в autocommit — частичные записи!). MySQL такой переменной не имеет.
- Вывод для собеседования: поведение изоляции — свойство конкретной СУБД и версии; переносимые решения — атомарный условный UPDATE, `SELECT ... FOR UPDATE`, уникальные ограничения и ретраи.
