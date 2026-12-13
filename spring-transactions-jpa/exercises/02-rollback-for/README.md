# Checked exception

## Условие

`withdraw` кидает checked `InsufficientFundsException` и откатывает списание.

## Что проверяют тесты

Баланс 100 не меняется при снятии 150 и становится 60 при снятии 40.

## Подсказки

По умолчанию откат только для runtime. Нужен `rollbackFor = Exception.class`.

## Вопросы для самопроверки

1. Почему checked exception коммитит транзакцию?
2. Где именно Spring решает откатывать?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
