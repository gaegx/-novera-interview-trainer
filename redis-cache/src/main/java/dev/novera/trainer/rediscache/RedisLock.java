package dev.novera.trainer.rediscache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Упражнение 03 «TTL и fencing».
 * tryLock отпускает лок только со своим токеном, а запись со старым fence отклоняется.
 * Реализуйте {@code tryLock}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl redis-cache test -Dtest=RedisCacheTest}.
 */
public class RedisLock {
    private final StringRedisTemplate redis;

    public RedisLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Optional<Handle> tryLock(String name, Duration ttl) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        String token = UUID.randomUUID().toString();
        String script = """
                if redis.call('set', KEYS[1], ARGV[1], 'NX', 'PX', ARGV[2]) then
                  return redis.call('incr', KEYS[2])
                end
                return nil
                """;
        Long fence = redis.execute(RedisScript.of(script, Long.class),
                List.of("lock:" + name, "fence:" + name), token, Long.toString(ttl.toMillis()));
        if (fence == null) {
            return Optional.empty();
        }
        return Optional.of(new Handle(token, fence));
    }

    public boolean unlock(String name, String token) {
        String script = """
                if redis.call('get', KEYS[1]) == ARGV[1] then
                  return redis.call('del', KEYS[1])
                end
                return 0
                """;
        Long removed = redis.execute(RedisScript.of(script, Long.class), List.of("lock:" + name), token);
        return removed != null && removed == 1L;
    }

    public boolean write(String resource, long fence, String value) {
        String script = """
                local current = tonumber(redis.call('get', KEYS[2]) or '0')
                if tonumber(ARGV[1]) >= current then
                  redis.call('set', KEYS[1], ARGV[2])
                  redis.call('set', KEYS[2], ARGV[1])
                  return 1
                end
                return 0
                """;
        Long ok = redis.execute(RedisScript.of(script, Long.class),
                List.of("data:" + resource, "data:" + resource + ":fence"), Long.toString(fence), value);
        return ok != null && ok == 1L;
    }

    public String read(String resource) {
        return redis.opsForValue().get("data:" + resource);
    }

    public record Handle(String token, long fence) {
    }
}
