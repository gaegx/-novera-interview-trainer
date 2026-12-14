# sql-practice

Восемь запросов с нуля на PostgreSQL. `./mvnw -pl sql-practice test`.

Схему и данные создаёт тест. Запрос пишется в файле `src/main/resources/sql`. Пока в файле есть маркер `exercise`, тест бросает `UnsupportedOperationException("exercise")`. Уберите маркер и оставьте один `SELECT`. Эталон — ветка `solutions`.

У каждого запроса ниже есть блок «Где решать».

## 01. Клиенты с не больше чем 5 счетами

Включая клиентов без счетов. `count(столбца)`, не `count(*)`.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/01-clients-at-most-five.sql`
- Колонки: `client_id`, `name`, `accounts`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 02. Вторая зарплата

`NULL` не считается. Одинаковые суммы — одна ступенька.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/02-second-highest-salary.sql`
- Колонка: `salary`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 03. Нарастающий остаток

Окно по счёту, рамка `ROWS`.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/03-running-balance.sql`
- Колонки: `id`, `account_id`, `amount`, `balance`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 04. Топ-2 в отделе

Ничья по зарплате решается меньшим `id`.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/04-top-n-per-group.sql`
- Колонки: `id`, `dept`, `salary`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 05. Сеансы со свободными местами

Сеанс без билетов остаётся. Полностью проданный — нет.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/05-sessions-free-seats.sql`
- Колонки: `session_id`, `title`, `free_seats`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 06. Дубликаты почты

Адрес и сколько раз он встречается, если больше одного.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/06-duplicate-emails.sql`
- Колонки: `email`, `copies`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 07. Острова дней

Непрерывные серии календарных дней одного пользователя.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/07-gaps-and-islands.sql`
- Колонки: `user_id`, `start_day`, `end_day`, `days`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`

## 08. Покупатели без заказов

В заказах бывает `client_id IS NULL`. `NOT IN` здесь вернёт пусто.

### Где решать

- Файл: `sql-practice/src/main/resources/sql/08-customers-without-orders.sql`
- Колонки: `client_id`, `name`
- Тест: `SqlPracticeTest`
- Команда: `./mvnw -pl sql-practice test -Dtest=SqlPracticeTest`
