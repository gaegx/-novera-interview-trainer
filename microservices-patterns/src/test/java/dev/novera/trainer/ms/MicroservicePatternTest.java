package dev.novera.trainer.ms;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.novera.trainer.ms.choreography.ChoreographedBooking;
import dev.novera.trainer.ms.contract.ContractApplication;
import dev.novera.trainer.ms.contract.ContractVerifier;
import dev.novera.trainer.ms.messaging.TransactionalMessaging;
import dev.novera.trainer.ms.resilience.CircuitBreaker;
import dev.novera.trainer.ms.saga.SagaContext;
import dev.novera.trainer.ms.saga.SagaOrchestrator;
import dev.novera.trainer.ms.saga.SagaStep;
import dev.novera.trainer.ms.trace.TraceContext;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MicroservicePatternTest {

    @Test
    void orchestratedSagaCompensatesInReverseOrder() {
        SagaContext context = new SagaContext();
        SagaStep payment = step("payment", contextKey -> context.put("payment", "CAPTURED"), () -> context.put("payment", "REFUNDED"));
        SagaStep inventory = new SagaStep() {
            @Override
            public String name() {
                return "inventory";
            }

            @Override
            public void execute(SagaContext ctx) {
                throw new IllegalStateException("out of stock");
            }

            @Override
            public void compensate(SagaContext ctx) {
                ctx.put("inventory", "RELEASED");
            }
        };
        SagaStep shipping = step("shipping", ctx -> ctx.put("shipping", "SHIPPED"), () -> context.put("shipping", "CANCELLED"));

        var result = new SagaOrchestrator().run(List.of(payment, inventory, shipping), context);

        assertThat(result.completed()).isFalse();
        assertThat(result.compensatedSteps()).containsExactly("payment");
        assertThat(context.get("payment")).isEqualTo("REFUNDED");
        assertThat(context.log()).doesNotContain("shipping=SHIPPED");
    }

    @Test
    void choreographyRefundsWithoutACoordinatorAndKeepsTheTrace() {
        ChoreographedBooking booking = new ChoreographedBooking();
        TraceContext.open("0123456789abcdef0123456789abcdef");
        try {
            booking.place("o-1", 40, "missing");
        } finally {
            TraceContext.clear();
        }
        assertThat(booking.isCaptured("o-1")).isFalse();
        assertThat(booking.events()).containsExactly("OrderPlaced", "PaymentTaken", "InventoryRejected", "RefundIssued");
        assertThat(booking.inventoryTraceIds()).containsExactly("0123456789abcdef0123456789abcdef");

        ChoreographedBooking ok = new ChoreographedBooking();
        ok.place("o-2", 15, "seat");
        assertThat(ok.isCaptured("o-2")).isTrue();
        assertThat(ok.events()).contains("InventoryReserved");
        assertThat(ok.events()).doesNotContain("RefundIssued");
    }

    @Test
    void outboxRollsBackTheMarkWhenSendCrashesAndInboxDedupes() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:ms-" + System.nanoTime() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        TransactionalMessaging messaging = new TransactionalMessaging(dataSource);
        messaging.migrate();
        messaging.place("order-9", 25);
        assertThat(messaging.unpublished()).isEqualTo(1);

        assertThatThrownBy(() -> messaging.dispatch(message -> {
            throw new IllegalStateException("crash after send");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(messaging.unpublished()).isEqualTo(1);

        AtomicInteger sent = new AtomicInteger();
        assertThat(messaging.dispatch(message -> sent.incrementAndGet())).isEqualTo(1);
        assertThat(messaging.unpublished()).isZero();
        assertThat(sent).hasValue(1);

        assertThat(messaging.consume("order-9", 25)).isTrue();
        assertThat(messaging.consume("order-9", 25)).isFalse();
        assertThat(messaging.balance()).isEqualTo(25);
    }

    @Test
    void traceContextSurvivesAnExecutorHop() throws Exception {
        TraceContext.open("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
        try {
            String seen = executor.submit(TraceContext.wrap(TraceContext::currentTraceId)).get();
            assertThat(seen).isEqualTo("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        } finally {
            executor.shutdownNow();
            TraceContext.clear();
        }
    }

    @Test
    void circuitOpensHalfOpensAndClosesOnAFakeClock() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        CircuitBreaker breaker = new CircuitBreaker(3, Duration.ofSeconds(5), clock);
        AtomicInteger calls = new AtomicInteger();
        assertThatThrownBy(() -> breaker.call(() -> {
            calls.incrementAndGet();
            throw new IllegalStateException("down");
        })).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> breaker.call(() -> {
            calls.incrementAndGet();
            throw new IllegalStateException("down");
        })).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> breaker.call(() -> {
            calls.incrementAndGet();
            throw new IllegalStateException("down");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(breaker.state()).isEqualTo(CircuitBreaker.State.OPEN);
        assertThatThrownBy(() -> breaker.call(() -> {
            calls.incrementAndGet();
            return "no";
        })).isInstanceOf(CircuitBreaker.CircuitOpenException.class);
        assertThat(calls).hasValue(3);

        clock.advance(Duration.ofSeconds(5));
        assertThat(breaker.call(() -> {
            calls.incrementAndGet();
            return "up";
        })).isEqualTo("up");
        assertThat(breaker.state()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(calls).hasValue(4);
    }

    private static SagaStep step(String name, java.util.function.Consumer<SagaContext> execute, Runnable compensate) {
        return new SagaStep() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public void execute(SagaContext context) {
                execute.accept(context);
            }

            @Override
            public void compensate(SagaContext context) {
                compensate.run();
            }
        };
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}

@SpringBootTest(classes = ContractApplication.class)
@AutoConfigureMockMvc
class ContractTest {
    @Autowired
    MockMvc mockMvc;

    @Test
    void providerSatisfiesTheConsumerContract() throws Exception {
        String json = new String(new ClassPathResource("contracts/get-order.json").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        ContractVerifier.verify(json, mockMvc);
        assertThat(new ObjectMapper().readTree(json).get("provider").asText()).isEqualTo("order-service");
    }
}
