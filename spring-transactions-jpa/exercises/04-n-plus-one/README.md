# Счётчик запросов

## Условие

Три заказа с товарами читаются без N+1. `open-in-view=false`.

## Что проверяют тесты

Hibernate statistics: `prepareStatementCount <= 2`, у каждого заказа два имени.

## Подсказки

Join fetch или entity graph. `findAll` + lazy даёт 1+N.

## Вопросы для самопроверки

1. Почему статистика Hibernate честнее, чем «просто залогировать SQL глазами»?
2. Как join fetch размножает строки заказа?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
