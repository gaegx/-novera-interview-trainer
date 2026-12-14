# ai-agent-tools

Цикл инструментов, ретраи, идемпотентный side effect, реестр в духе MCP. `./mvnw -pl ai-agent-tools test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Цикл и предел шагов

Условие: [exercises/01-tool-loop](exercises/01-tool-loop/).

### Где решать

- Файл: `ai-agent-tools/src/main/java/dev/novera/trainer/tools/ToolLoop.java`
- Класс: `ToolLoop`
- Методы: `run` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentToolsTest`
- Команда: `./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest`

## 02. Ретраи и ошибки аргументов

Условие: [exercises/02-tool-retries](exercises/02-tool-retries/).

### Где решать

- Файл: `ai-agent-tools/src/main/java/dev/novera/trainer/tools/ToolExecutor.java`
- Класс: `ToolExecutor`
- Методы: `execute` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentToolsTest`
- Команда: `./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest`

## 03. Повторный charge

Условие: [exercises/03-idempotent-side-effect](exercises/03-idempotent-side-effect/).

### Где решать

- Файл: `ai-agent-tools/src/main/java/dev/novera/trainer/tools/ChargeLedger.java`
- Класс: `ChargeLedger`
- Методы: `charge` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentToolsTest`
- Команда: `./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest`

## 04. Реестр и JSON Schema

Условие: [exercises/04-mcp-registry](exercises/04-mcp-registry/).

### Где решать

- Файл: `ai-agent-tools/src/main/java/dev/novera/trainer/tools/ToolRegistry.java`
- Класс: `ToolRegistry`
- Методы: `call` — бросает `UnsupportedOperationException("exercise")`
- Тест: `AgentToolsTest`
- Команда: `./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest`
