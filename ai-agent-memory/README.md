# ai-agent-memory

Память агента: окно, сжатие фейковой моделью, semantic и episodic, сборка контекста, PII. Аналог узлов LangGraph, код на Java. `./mvnw -pl ai-agent-memory test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Окно и бюджет токенов

Условие: [exercises/01-conversation-buffer](exercises/01-conversation-buffer/).

### Где решать

- Файл: `ai-agent-memory/src/main/java/dev/novera/trainer/memory/ConversationBuffer.java`
- Класс: `ConversationBuffer`
- Методы: `window` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentMemoryTest`
- Команда: `./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest`

## 02. Сжатие фейковой моделью

Условие: [exercises/02-summary-compression](exercises/02-summary-compression/).

### Где решать

- Файл: `ai-agent-memory/src/main/java/dev/novera/trainer/memory/SummarizingBuffer.java`
- Класс: `SummarizingBuffer`
- Методы: `compress` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentMemoryTest`
- Команда: `./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest`

## 03. Факты: ключ, дедуп, забывание

Условие: [exercises/03-semantic-memory](exercises/03-semantic-memory/).

### Где решать

- Файл: `ai-agent-memory/src/main/java/dev/novera/trainer/memory/SemanticMemory.java`
- Класс: `SemanticMemory`
- Методы: `remember` — бросает `UnsupportedOperationException("exercise")`; `forget` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `AgentMemoryTest`
- Команда: `./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest`

## 04. Эпизоды

Условие: [exercises/04-episodic-memory](exercises/04-episodic-memory/).

### Где решать

- Файл: `ai-agent-memory/src/main/java/dev/novera/trainer/memory/EpisodicMemory.java`
- Класс: `EpisodicMemory`
- Методы: `record` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentMemoryTest`
- Команда: `./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest`

## 05. Сборка контекста

Условие: [exercises/05-context-assembly](exercises/05-context-assembly/).

### Где решать

- Файл: `ai-agent-memory/src/main/java/dev/novera/trainer/memory/ContextAssembler.java`
- Класс: `ContextAssembler`
- Методы: `assemble` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentMemoryTest`
- Команда: `./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest`

## 06. PII до записи

Условие: [exercises/06-pii-redaction](exercises/06-pii-redaction/).

### Где решать

- Файл: `ai-agent-memory/src/main/java/dev/novera/trainer/memory/PiiRedactor.java`
- Класс: `PiiRedactor`
- Методы: `redact` — бросает `UnsupportedOperationException("exercise")`
- Тест зовёт RedactingSemanticMemory.remember, а тот вызывает redact.
- Тест: `AgentMemoryTest`
- Команда: `./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest`
