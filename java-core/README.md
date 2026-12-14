# java-core

Контракты Java, без Spring. Запускайте `./mvnw -pl java-core test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. equals, hashCode и изменяемый ключ

Условие: [exercises/01-equals-hashcode](exercises/01-equals-hashcode/).

### Где решать

- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/equals/Money.java`
- Класс: `Money`
- Методы: `Money(BigDecimal, String)` — бросает `UnsupportedOperationException("exercise")`
- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/equals/ProfileDirectory.java`
- Класс: `ProfileDirectory`
- Методы: `put` — бросает `UnsupportedOperationException("exercise")`
- Тест: `MoneyAndDirectoryTest`
- Команда: `./mvnw -pl java-core test -Dtest=MoneyAndDirectoryTest`

## 02. PECS: copy и Stack

Условие: [exercises/02-generics-pecs](exercises/02-generics-pecs/).

### Где решать

- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/generics/CollectionOps.java`
- Класс: `CollectionOps`
- Методы: `copy`, `countMatching` — бросают `UnsupportedOperationException("exercise")`
- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/generics/Stack.java`
- Класс: `Stack`
- Методы: `pushAll` — бросает `UnsupportedOperationException("exercise")`; `popAll` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `PecsTest`
- Команда: `./mvnw -pl java-core test -Dtest=PecsTest`

## 03. Защитное копирование

Условие: [exercises/03-immutability](exercises/03-immutability/).

### Где решать

- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/immutability/Order.java`
- Класс: `Order`
- Методы: `Order(String, List<String>, Date)` — бросает `UnsupportedOperationException("exercise")`
- Тест: `OrderImmutabilityTest`
- Команда: `./mvnw -pl java-core test -Dtest=OrderImmutabilityTest`

## 04. Коллекторы, порядок, параллель

Условие: [exercises/04-streams-collectors](exercises/04-streams-collectors/).

### Где решать

- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/streams/OrderAnalytics.java`
- Класс: `OrderAnalytics`
- Методы: `revenueByCategory`, `namesByStock`, `stats` — бросают `UnsupportedOperationException("exercise")`; `topCategories` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `OrderAnalyticsTest`
- Команда: `./mvnw -pl java-core test -Dtest=OrderAnalyticsTest`

## 05. sealed и pattern matching

Условие: [exercises/05-records-sealed](exercises/05-records-sealed/).

### Где решать

- Файл: `java-core/src/main/java/dev/novera/trainer/javacore/patterns/PaymentCalculator.java`
- Класс: `PaymentCalculator`
- Методы: `captured`, `label` — бросают `UnsupportedOperationException("exercise")`
- Тест: `PaymentCalculatorTest`
- Команда: `./mvnw -pl java-core test -Dtest=PaymentCalculatorTest`
