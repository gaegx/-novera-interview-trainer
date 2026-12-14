# Виртуальные потоки

## Условие

`TaskRunner.run` выполняет задачи на виртуальных потоках.

## Что проверяют тесты

Все 32 флага `Thread.currentThread().isVirtual()` истинны.

## Подсказки

`Executors.newVirtualThreadPerTaskExecutor()`. Обычный fixed pool даёт platform threads.

## Вопросы для самопроверки

1. Чем виртуальный поток отличается от платформенного при блокирующем I/O?
2. Почему проверка `isVirtual()` надёжнее замера времени?

Эквиваленты вне Java (Python, LangGraph, LlamaIndex) разобраны в PDF из `docs/pdf/`. Здесь тот же механизм на Java, чтобы гонять тесты офлайн.
