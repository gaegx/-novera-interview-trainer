# redis-cache

Redis 7. Локи, fence, окно. `./mvnw -pl redis-cache test`.

Упражнения в `exercises/`. Эталон — ветка `solutions`.

У каждого упражнения ниже есть блок «Где решать».

## 01. Инвалидация

Условие: [exercises/01-cache-aside](exercises/01-cache-aside/).

### Где решать

- Файл: `redis-cache/src/main/java/dev/novera/trainer/rediscache/ProductCache.java`
- Класс: `ProductCache`
- Методы: `get` — бросает `UnsupportedOperationException("exercise")`; `update` — заглушки `UnsupportedOperationException("exercise")` нет
- Тест: `RedisCacheTest`
- Команда: `./mvnw -pl redis-cache test -Dtest=RedisCacheTest`

## 02. Толпа на промах

Условие: [exercises/02-stampede](exercises/02-stampede/).

### Где решать

- Файл: `redis-cache/src/main/java/dev/novera/trainer/rediscache/ProductCache.java`
- Класс: `ProductCache`
- Методы: `get` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RedisCacheTest`
- Команда: `./mvnw -pl redis-cache test -Dtest=RedisCacheTest`

## 03. TTL и fencing

Условие: [exercises/03-distributed-lock](exercises/03-distributed-lock/).

### Где решать

- Файл: `redis-cache/src/main/java/dev/novera/trainer/rediscache/RedisLock.java`
- Класс: `RedisLock`
- Методы: `tryLock` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RedisCacheTest`
- Команда: `./mvnw -pl redis-cache test -Dtest=RedisCacheTest`

## 04. Скользящее окно

Условие: [exercises/04-rate-limiter](exercises/04-rate-limiter/).

### Где решать

- Файл: `redis-cache/src/main/java/dev/novera/trainer/rediscache/SlidingWindowLimiter.java`
- Класс: `SlidingWindowLimiter`
- Методы: `tryAcquire` — бросает `UnsupportedOperationException("exercise")`
- Тест: `RedisCacheTest`
- Команда: `./mvnw -pl redis-cache test -Dtest=RedisCacheTest`
