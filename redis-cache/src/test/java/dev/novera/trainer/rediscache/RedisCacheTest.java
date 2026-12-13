package dev.novera.trainer.rediscache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = {RedisApplication.class, RedisCacheTest.Extra.class})
class RedisCacheTest {

    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        REDIS.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired StringRedisTemplate redis;
    @Autowired ProductCache cache;
    @Autowired ProductRepository repository;
    @Autowired RedisLock locks;
    @Autowired SlidingWindowLimiter limiter;

    @BeforeEach
    void flush() {
        redis.getConnectionFactory().getConnection().serverCommands().flushAll();
        repository.resetLoads();
        repository.save(new Product(1, "seat", 100));
    }

    @Test
    void cacheAsideInvalidatesOnUpdateAndCollapsesAStampede() throws Exception {
        assertThat(cache.get(1).price()).isEqualTo(100);
        assertThat(cache.get(1).price()).isEqualTo(100);
        assertThat(repository.loads()).isEqualTo(1);
        cache.update(new Product(1, "seat", 180));
        repository.resetLoads();
        assertThat(cache.get(1).price()).isEqualTo(180);
        assertThat(repository.loads()).isEqualTo(1);

        redis.delete("product:1");
        repository.resetLoads();
        ExecutorService executor = Executors.newFixedThreadPool(12);
        List<Future<Product>> futures = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            futures.add(executor.submit(() -> cache.get(1)));
        }
        for (Future<Product> future : futures) {
            assertThat(future.get().price()).isEqualTo(180);
        }
        executor.shutdownNow();
        assertThat(repository.loads()).isEqualTo(1);
    }

    @Test
    void lockUnlockChecksTheTokenAndWriteRejectsAStaleFence() throws Exception {
        var first = locks.tryLock("seat", Duration.ofMillis(200)).orElseThrow();
        assertThat(locks.tryLock("seat", Duration.ofSeconds(5))).isEmpty();
        assertThat(locks.unlock("seat", "wrong")).isFalse();
        assertThat(locks.tryLock("seat", Duration.ofSeconds(5))).isEmpty();
        assertThat(locks.unlock("seat", first.token())).isTrue();

        var early = locks.tryLock("job", Duration.ofMillis(150)).orElseThrow();
        Thread.sleep(250);
        var later = locks.tryLock("job", Duration.ofSeconds(5)).orElseThrow();
        assertThat(later.fence()).isGreaterThan(early.fence());
        assertThat(locks.unlock("job", early.token())).isFalse();
        assertThat(locks.write("job", later.fence(), "B")).isTrue();
        assertThat(locks.write("job", early.fence(), "C")).isFalse();
        assertThat(locks.read("job")).isEqualTo("B");
    }

    @Test
    void slidingWindowUsesTheInjectedClockAndIsAtomic() throws Exception {
        Instant now = Instant.parse("2026-03-01T00:00:00Z");
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire("api", 3, Duration.ofSeconds(10), now)).isTrue();
        }
        assertThat(limiter.tryAcquire("api", 3, Duration.ofSeconds(10), now.plusMillis(10))).isFalse();
        assertThat(limiter.tryAcquire("api", 3, Duration.ofSeconds(10), now.plusSeconds(11))).isTrue();

        ExecutorService executor = Executors.newFixedThreadPool(20);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            futures.add(executor.submit(() -> limiter.tryAcquire("burst", 5, Duration.ofSeconds(30), now)));
        }
        int allowed = 0;
        for (Future<Boolean> future : futures) {
            if (future.get()) {
                allowed++;
            }
        }
        executor.shutdownNow();
        assertThat(allowed).isEqualTo(5);
    }

    @TestConfiguration
    static class Extra {
        @Bean
        ProductRepository productRepository() {
            return new ProductRepository();
        }

        @Bean
        RedisLock redisLock(StringRedisTemplate redis) {
            return new RedisLock(redis);
        }

        @Bean
        SlidingWindowLimiter slidingWindowLimiter(StringRedisTemplate redis) {
            return new SlidingWindowLimiter(redis);
        }
    }
}
