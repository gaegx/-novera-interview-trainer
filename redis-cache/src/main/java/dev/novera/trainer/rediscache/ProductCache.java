package dev.novera.trainer.rediscache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * В этом классе несколько упражнений.
 *
 * Упражнение 01 «Инвалидация».
 * Второй get не ходит в БД, update стирает ключ, и следующий get видит новую цену.
 * Реализуйте {@code get}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code update}.
 *
 * Упражнение 02 «Толпа на промах».
 * Двенадцать потоков на холодный ключ вызывают loader один раз.
 * Реализуйте {@code get}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Тест: {@code ./mvnw -pl redis-cache test -Dtest=RedisCacheTest}.
 */
@Service
public class ProductCache {
    private final StringRedisTemplate redis;
    private final ProductRepository repository;

    public ProductCache(StringRedisTemplate redis, ProductRepository repository) {
        this.redis = redis;
        this.repository = repository;
    }

    public Product get(long id) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        String cached = redis.opsForValue().get(key(id));
        if (cached != null) {
            return Product.parse(cached);
        }
        String token = UUID.randomUUID().toString();
        Boolean locked = redis.opsForValue().setIfAbsent(lock(id), token, Duration.ofSeconds(5));
        if (!Boolean.TRUE.equals(locked)) {
            for (int i = 0; i < 50; i++) {
                String filled = redis.opsForValue().get(key(id));
                if (filled != null) {
                    return Product.parse(filled);
                }
                try {
                    Thread.sleep(20);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(ex);
                }
            }
        }
        try {
            Product loaded = repository.load(id);
            redis.opsForValue().set(key(id), loaded.encode(), Duration.ofSeconds(30));
            return loaded;
        } finally {
            String script = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
            redis.execute(org.springframework.data.redis.core.script.RedisScript.of(script, Long.class), java.util.List.of(lock(id)), token);
        }
    }

    public void update(Product product) {
        repository.save(product);
        redis.delete(key(product.id()));
    }

    private static String key(long id) {
        return "product:" + id;
    }

    private static String lock(long id) {
        return "product:" + id + ":lock";
    }
}
