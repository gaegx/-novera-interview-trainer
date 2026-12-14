package dev.novera.trainer.rediscache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Упражнение 04 «Скользящее окно».
 * tryAcquire считает скользящее окно по переданным часам и делает это атомарно.
 * Реализуйте {@code tryAcquire}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl redis-cache test -Dtest=RedisCacheTest}.
 */
public class SlidingWindowLimiter {
    private final StringRedisTemplate redis;

    public SlidingWindowLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean tryAcquire(String key, int limit, Duration window, Instant now) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        String script = """
                local now = tonumber(ARGV[1])
                local window = tonumber(ARGV[2])
                local limit = tonumber(ARGV[3])
                redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, now - window)
                local count = redis.call('ZCARD', KEYS[1])
                if count >= limit then
                  return 0
                end
                redis.call('ZADD', KEYS[1], now, ARGV[4])
                redis.call('PEXPIRE', KEYS[1], window)
                return 1
                """;
        Long allowed = redis.execute(RedisScript.of(script, Long.class), List.of("rate:" + key),
                Long.toString(now.toEpochMilli()), Long.toString(window.toMillis()), Integer.toString(limit), UUID.randomUUID().toString());
        return allowed != null && allowed == 1L;
    }
}
