# Pact-стиль

## Условие

Провайдер `GET /orders/10` отдаёт тело контракта из `contracts/get-order.json`: id, status, total.

## Что проверяют тесты

`ContractVerifier` гоняет MockMvc и сравнивает JSON.

## Подсказки

Это упрощённый consumer-driven contract. В проде то же делают Spring Cloud Contract или Pact JVM и брокер. Поле `order_id` вместо `id` контракт не пройдёт.

## Вопросы для самопроверки

1. Кто хозяин контракта: потребитель или провайдер?
2. Чем контрактный тест отличается от «просто MockMvc на свой контроллер»?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
