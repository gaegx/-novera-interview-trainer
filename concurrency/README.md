# concurrency

Гонки, которые тест делает детерминированными через `Interleave`, а не «прогони 1000 раз и посмотри». `./mvnw -pl concurrency test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Потерянные обновления из пула потоков

Условие: [exercises/01-arraylist-race](exercises/01-arraylist-race/).

### Где решать

- Файл: `concurrency/src/main/java/dev/novera/trainer/concurrency/VisitAggregator.java`
- Класс: `VisitAggregator`
- Методы: `record` — бросает `UnsupportedOperationException("exercise")`
- Тест: `ConcurrencyTest`
- Команда: `./mvnw -pl concurrency test -Dtest=ConcurrencyTest`

## 02. Fan-out, ошибка на элемент, таймаут

Условие: [exercises/02-completable-future](exercises/02-completable-future/).

### Где решать

- Файл: `concurrency/src/main/java/dev/novera/trainer/concurrency/FanOutFetcher.java`
- Класс: `FanOutFetcher`
- Методы: `fetchAll` — бросает `UnsupportedOperationException("exercise")`
- Тест: `ConcurrencyTest`
- Команда: `./mvnw -pl concurrency test -Dtest=ConcurrencyTest`

## 03. Один loader на ключ

Условие: [exercises/03-loading-cache](exercises/03-loading-cache/).

### Где решать

- Файл: `concurrency/src/main/java/dev/novera/trainer/concurrency/LoadingCache.java`
- Класс: `LoadingCache`
- Методы: `get` — бросает `UnsupportedOperationException("exercise")`
- Тест: `ConcurrencyTest`
- Команда: `./mvnw -pl concurrency test -Dtest=ConcurrencyTest`

## 04. Перевод между счетами

Условие: [exercises/04-deadlock](exercises/04-deadlock/).

### Где решать

- Файл: `concurrency/src/main/java/dev/novera/trainer/concurrency/TransferService.java`
- Класс: `TransferService`
- Методы: `transfer` — бросает `UnsupportedOperationException("exercise")`
- Тест: `ConcurrencyTest`
- Команда: `./mvnw -pl concurrency test -Dtest=ConcurrencyTest`

## 05. Блокирующий конвейер

Условие: [exercises/05-blocking-queue](exercises/05-blocking-queue/).

### Где решать

- Файл: `concurrency/src/main/java/dev/novera/trainer/concurrency/Pipeline.java`
- Класс: `Pipeline`
- Методы: `put` — бросает `UnsupportedOperationException("exercise")`; `take` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `ConcurrencyTest`
- Команда: `./mvnw -pl concurrency test -Dtest=ConcurrencyTest`

## 06. Виртуальные потоки

Условие: [exercises/06-virtual-threads](exercises/06-virtual-threads/).

### Где решать

- Файл: `concurrency/src/main/java/dev/novera/trainer/concurrency/TaskRunner.java`
- Класс: `TaskRunner`
- Методы: `run` — бросает `UnsupportedOperationException("exercise")`
- Тест: `ConcurrencyTest`
- Команда: `./mvnw -pl concurrency test -Dtest=ConcurrencyTest`
