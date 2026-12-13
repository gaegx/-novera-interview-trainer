# sealed и pattern matching

## Условие

`PaymentCalculator` суммирует только `Approved`. `Declined` и `ManualReview` дают ноль. `label` — стабильные строки. `null` — `IllegalArgumentException`.

## Что проверяют тесты

`PaymentCalculatorTest` проверяет сумму, метки и отказ на null.

## Подсказки

Switch по sealed-типу в Java 21 обязан быть исчерпывающим. Не добавляйте сумму в ветке review.

## Вопросы для самопроверки

1. Чем record отличается от класса с equals, который вы написали руками?
2. Почему `default` в switch по sealed прячет ошибку при новом подтипе?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
