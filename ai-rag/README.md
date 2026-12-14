# ai-rag

Офлайн RAG: хеш-эмбеддер вместо API, pgvector для настоящего поиска. `./mvnw -pl ai-rag test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Нарезка текста

Условие: [exercises/01-chunking](exercises/01-chunking/).

### Где решать

- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/TextChunker.java`
- Класс: `TextChunker`
- Методы: `chunk` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RagTest`
- Команда: `./mvnw -pl ai-rag test -Dtest=RagTest`

## 02. Косинус и порядок

Условие: [exercises/02-cosine](exercises/02-cosine/).

### Где решать

- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/InMemoryVectorIndex.java`
- Класс: `InMemoryVectorIndex`
- Методы: `search` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RagTest`
- Команда: `./mvnw -pl ai-rag test -Dtest=RagTest`

## 03. Поиск в Postgres

Условие: [exercises/03-pgvector](exercises/03-pgvector/).

### Где решать

- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/PgVectorStore.java`
- Класс: `PgVectorStore`
- Методы: `searchVector` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RagTest`
- Команда: `./mvnw -pl ai-rag test -Dtest=RagTest`

## 04. Reciprocal rank fusion

Условие: [exercises/04-hybrid-rrf](exercises/04-hybrid-rrf/).

### Где решать

- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/HybridSearch.java`
- Класс: `HybridSearch`
- Методы: `fuse` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RagTest`
- Команда: `./mvnw -pl ai-rag test -Dtest=RagTest`

## 05. JSON модели и один ремонт

Условие: [exercises/05-structured-output](exercises/05-structured-output/).

### Где решать

- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/StructuredOutputParser.java`
- Класс: `StructuredOutputParser`
- Методы: `parse` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RagTest`
- Команда: `./mvnw -pl ai-rag test -Dtest=RagTest`

## 06. Инъекции и recall@k

Условие: [exercises/06-injection-and-eval](exercises/06-injection-and-eval/).

### Где решать

- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/PromptGuard.java`
- Класс: `PromptGuard`
- Методы: `inspect` — бросает `UnsupportedOperationException("exercise")`
- Файл: `ai-rag/src/main/java/dev/novera/trainer/rag/RetrievalEval.java`
- Класс: `RetrievalEval`
- Методы: `recallAtK` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RagTest`
- Команда: `./mvnw -pl ai-rag test -Dtest=RagTest`
