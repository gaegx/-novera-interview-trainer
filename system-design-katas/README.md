# system-design-katas

Короткие ядра: бакет, билеты, идемпотентный кэш. Вопросы по дизайну AI-систем — ниже. `./mvnw -pl system-design-katas test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Token bucket

Условие: [exercises/01-token-bucket](exercises/01-token-bucket/).

### Где решать

- Файл: `system-design-katas/src/main/java/dev/novera/trainer/kata/TokenBucket.java`
- Класс: `TokenBucket`
- Методы: `tryAcquire` — бросает `UnsupportedOperationException("exercise")`
- Тест: `KataTest`
- Команда: `./mvnw -pl system-design-katas test -Dtest=KataTest`

## 02. Билеты без двойной продажи

Условие: [exercises/02-ticket-office](exercises/02-ticket-office/).

### Где решать

- Файл: `system-design-katas/src/main/java/dev/novera/trainer/kata/TicketOffice.java`
- Класс: `TicketOffice`
- Методы: `book` — бросает `UnsupportedOperationException("exercise")`
- Тест: `KataTest`
- Команда: `./mvnw -pl system-design-katas test -Dtest=KataTest`

## 03. Кэш идемпотентности

Условие: [exercises/03-idempotency-store](exercises/03-idempotency-store/).

### Где решать

- Файл: `system-design-katas/src/main/java/dev/novera/trainer/kata/IdempotencyStore.java`
- Класс: `IdempotencyStore`
- Методы: `execute` — бросает `UnsupportedOperationException("exercise")`
- Тест: `KataTest`
- Команда: `./mvnw -pl system-design-katas test -Dtest=KataTest`

## Вопросы по дизайну AI-систем

Ответы пишите себе внизу файла, код тесты не проверяют. Это часть каты, не «лишний README».

### RAG по документам

1. Где режете документ и почему overlap зависит от вопроса, а не от «512 токенов потому что так принято»?
2. Что ломается раньше: эмбеддер, чанкинг или отсутствие метаданных (источник, версия, ACL)?
3. Как устроен гибрид lexical+vector и зачем RRF, если можно сложить скоры?
4. Как измеряете качество до прода: recall@k на размеченном наборе, а не «мне понравился ответ»?
5. Где храните векторы и как удаляете документ так, чтобы чанки не остались?

### Агент с инструментами

1. Чем цикл «модель → tool → observation» отличается от одного длинного промпта?
2. Где предел шагов и что видит пользователь, когда он сработал?
3. Какие ошибки инструмента ретраятся, а какие возвращаются модели как факт?
4. Как идемпотентность инструмента связана с таймаутом «не знаю, применилось или нет»?
5. Как в контекст попадают system, summary, факты, эпизоды и последние реплики, и что выкидывается первым при нехватке бюджета?
6. В какой момент вырезается PII: до записи в память или только в ответе?

### Пайплайн загрузки

1. Какие шаги идемпотентны: хеш файла, повторный parse, повторный embed?
2. Где транзакционная граница между объектным хранилищем, Postgres и индексом? Что чистит сироты?
3. Как версионируете документ, если автор залил новый PDF с тем же именем?
4. Как протаскиваете trace id от загрузки до ответа агента?
