# kafka

Настоящие Kafka и Postgres. `./mvnw -pl kafka test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Двойная доставка

Условие: [exercises/01-idempotent-consumer](exercises/01-idempotent-consumer/).

### Где решать

- Файл: `kafka/src/main/java/dev/novera/trainer/kafkatrainer/PaymentApplier.java`
- Класс: `PaymentApplier`
- Методы: `apply` — бросает `UnsupportedOperationException("exercise")`
- Тест: `KafkaTrainerTest`
- Команда: `./mvnw -pl kafka test -Dtest=KafkaTrainerTest`

## 02. Крах между send и mark

Условие: [exercises/02-transactional-outbox](exercises/02-transactional-outbox/).

### Где решать

- Файл: `kafka/src/main/java/dev/novera/trainer/kafkatrainer/OutboxRelay.java`
- Класс: `OutboxRelay`
- Методы: `publishBatch` — бросает `UnsupportedOperationException("exercise")`
- Тест: `KafkaTrainerTest`
- Команда: `./mvnw -pl kafka test -Dtest=KafkaTrainerTest`

## 03. Повтор и dead letter

Условие: [exercises/03-retry-dlt](exercises/03-retry-dlt/).

### Где решать

- Файл: `kafka/src/main/java/dev/novera/trainer/kafkatrainer/KafkaErrorConfig.java`
- Класс: `KafkaErrorConfig`
- Методы: `kafkaListenerContainerFactory` — заглушки `UnsupportedOperationException("exercise")` нет
- Слушатели PaymentListener.onPayment и PaymentListener.onDead заглушки не содержат.
- Тест: `KafkaTrainerTest`
- Команда: `./mvnw -pl kafka test -Dtest=KafkaTrainerTest`

## 04. Порядок по ключу

Условие: [exercises/04-key-ordering](exercises/04-key-ordering/).

### Где решать

- Файл: `kafka/src/main/java/dev/novera/trainer/kafkatrainer/KeyOrderedProcessor.java`
- Класс: `KeyOrderedProcessor`
- Методы: `submit` — бросает `UnsupportedOperationException("exercise")`
- Тест: `KafkaTrainerTest`
- Команда: `./mvnw -pl kafka test -Dtest=KafkaTrainerTest`
