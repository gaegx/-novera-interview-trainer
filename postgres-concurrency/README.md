# postgres-concurrency

Lost update и SQL. Три стратегии брони в одном модуле. `./mvnw -pl postgres-concurrency test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Три фикса брони места

Условие: [exercises/01-lost-update](exercises/01-lost-update/).

### Где решать

- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/AtomicSeatBooking.java`
- Класс: `AtomicSeatBooking`
- Методы: `book` — бросает `UnsupportedOperationException("exercise")`
- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/OptimisticSeatBooking.java`
- Класс: `OptimisticSeatBooking`
- Методы: `book` — бросает `UnsupportedOperationException("exercise")`
- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/booking/PessimisticSeatBooking.java`
- Класс: `PessimisticSeatBooking`
- Методы: `book` — бросает `UnsupportedOperationException("exercise")`
- Тест: `PostgresConcurrencyTest`
- Команда: `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

## 02. Очередь задач

Условие: [exercises/02-skip-locked](exercises/02-skip-locked/).

### Где решать

- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/jobs/JobQueue.java`
- Класс: `JobQueue`
- Методы: `claim` — бросает `UnsupportedOperationException("exercise")`
- Тест: `PostgresConcurrencyTest`
- Команда: `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

## 03. RANK и нарастающая сумма

Условие: [exercises/03-window-functions](exercises/03-window-functions/).

### Где решать

- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/sql/SqlLab.java`
- Класс: `SqlLab`
- Методы: `rankByDepartment` — бросает `UnsupportedOperationException("exercise")`
- Тест: `PostgresConcurrencyTest`
- Команда: `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

## 04. Дерево категорий

Условие: [exercises/04-recursive-cte](exercises/04-recursive-cte/).

### Где решать

- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/sql/SqlLab.java`
- Класс: `SqlLab`
- Методы: `categoryTree` — бросает `UnsupportedOperationException("exercise")`
- Тест: `PostgresConcurrencyTest`
- Команда: `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`

## 05. Индекс и план

Условие: [exercises/05-index-explain](exercises/05-index-explain/).

### Где решать

- Файл: `postgres-concurrency/src/main/java/dev/novera/trainer/pg/sql/SqlLab.java`
- Класс: `SqlLab`
- Методы: `ensureIndexes` — бросает `UnsupportedOperationException("exercise")`
- Тест: `PostgresConcurrencyTest`
- Команда: `./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest`
