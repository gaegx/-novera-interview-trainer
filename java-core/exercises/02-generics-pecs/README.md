# PECS: copy и Stack

## Условие

`copy` дописывает `List<? extends T>` в `List<? super T>`, не очищая и не разворачивая приёмник. `Stack.pushAll` / `popAll` принимают wildcard в нужную сторону и дописывают в уже непустую коллекцию.

## Что проверяют тесты

`PecsTest`: `List<Integer>` копируется в `List<Number>` с префиксом 9; `popAll` отдаёт вершину первой и не стирает элемент, который уже лежал в dest.

## Подсказки

PECS: producer — `extends`, consumer — `super`. `addAll` сохраняет порядок.

## Вопросы для самопроверки

1. Почему `List<Integer>` не является `List<Number>`?
2. Зачем `popAll` принимает `Collection<? super E>`, а не `Collection<E>`?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
