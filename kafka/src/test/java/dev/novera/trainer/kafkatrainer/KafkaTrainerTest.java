package dev.novera.trainer.kafkatrainer;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class KafkaTrainerTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    static {
        POSTGRES.start();
        KAFKA.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.producer.key-serializer", () -> StringSerializer.class.getName());
        registry.add("spring.kafka.producer.value-serializer", () -> StringSerializer.class.getName());
        registry.add("spring.kafka.consumer.auto-offset-reset", () -> "earliest");
        registry.add("spring.kafka.consumer.key-deserializer", () -> StringDeserializer.class.getName());
        registry.add("spring.kafka.consumer.value-deserializer", () -> StringDeserializer.class.getName());
        registry.add("spring.kafka.consumer.properties." + ConsumerConfig.ALLOW_AUTO_CREATE_TOPICS_CONFIG, () -> "true");
    }

    @Autowired PaymentApplier applier;
    @Autowired PaymentListener listener;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired OutboxRelay outbox;

    @BeforeEach
    void reset() {
        applier.migrate();
        applier.reset();
        listener.good.clear();
        listener.dead.clear();
        OutboxRelay.crashAfterSend = false;
    }

    @Test
    void duplicateKafkaDeliveryAppliesOnce() {
        String id = "evt-" + UUID.randomUUID();
        kafka.send("payments", id, id + "|10");
        kafka.send("payments", id, id + "|10");
        Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> applier.balance() == 10);
        Awaitility.await().during(Duration.ofMillis(400)).atMost(Duration.ofSeconds(2)).until(() -> applier.balance() == 10);
    }

    @Test
    void failingPayloadIsDeadLetteredAndAGoodOneIsAppliedOnce() {
        kafka.send("payments", "bad", "{\"fail\":true}");
        String id = "ok-" + UUID.randomUUID();
        kafka.send("payments", id, id + "|4");
        Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> listener.dead.stream().anyMatch(body -> body.contains("fail")));
        Awaitility.await().atMost(Duration.ofSeconds(20)).until(() -> applier.balance() >= 4);
    }

    @Test
    void crashBetweenSendAndMarkLeavesTheOutboxRowAndTheConsumerDedupes() {
        applier.migrate();
        outbox.place("order-1", "order-1|7");
        OutboxRelay.crashAfterSend = true;
        assertThatThrownBy(() -> outbox.publishBatch()).isInstanceOf(IllegalStateException.class);
        assertThat(outbox.unpublished()).isEqualTo(1);
        assertThat(outbox.publishBatch()).isEqualTo(1);
        assertThat(outbox.unpublished()).isZero();
        applier.apply("order-1", 7);
        applier.apply("order-1", 7);
        assertThat(applier.balance()).isEqualTo(7);
    }

    @Test
    void sameKeyIsOrderedAndDifferentKeysOverlap() throws Exception {
        KeyOrderedProcessor processor = new KeyOrderedProcessor();
        StringBuilder order = new StringBuilder();
        CountDownLatch k1Started = new CountDownLatch(1);
        AtomicBoolean k1Finished = new AtomicBoolean();
        CountDownLatch k2Done = new CountDownLatch(1);
        processor.submit("k1", () -> {
            k1Started.countDown();
            try {
                Thread.sleep(300);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            synchronized (order) {
                order.append("k1-1 ");
            }
            k1Finished.set(true);
        });
        processor.submit("k1", () -> {
            synchronized (order) {
                order.append("k1-2 ");
            }
        });
        assertThat(k1Started.await(2, TimeUnit.SECONDS)).isTrue();
        processor.submit("k2", () -> {
            synchronized (order) {
                order.append("k2-1 ");
            }
            k2Done.countDown();
        });
        assertThat(k2Done.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(k1Finished).isFalse();
        Awaitility.await().atMost(Duration.ofSeconds(2)).until(() -> order.toString().contains("k1-2"));
        assertThat(order.toString().indexOf("k1-1")).isLessThan(order.toString().indexOf("k1-2"));
    }
}
