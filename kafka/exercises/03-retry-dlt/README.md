# Повтор и dead letter

## Условие

Сообщение с `fail:true` после коротких ретраев оказывается в `payments.DLT`. Обычное сообщение применяется.

## Что проверяют тесты

Awaitility видит тело в DLT и баланс.

## Подсказки

`DefaultErrorHandler` + `DeadLetterPublishingRecoverer` + `FixedBackOff` в десятки миллисекунд, не секунд.

## Вопросы для самопроверки

1. Сколько попыток у `FixedBackOff(interval, maxAttempts)`?
2. Почему DLT без идемпотентного потребителя не спасает от дубля, который уже прошёл?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
