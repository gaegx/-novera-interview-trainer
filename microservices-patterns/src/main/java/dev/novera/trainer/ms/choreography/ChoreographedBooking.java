package dev.novera.trainer.ms.choreography;

import dev.novera.trainer.ms.trace.TraceContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Упражнение 02 «События вместо координатора».
 * place проводит бронь событиями, без центрального координатора.
 * Реализуйте {@code place}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
 *
 * Choreography: there is no coordinator calling compensate().
 * Each handler publishes the next event. Inventory rejection publishes a refund event.
 * Events carry the W3C traceparent so a handler on a fresh thread still sees the trace.
 */
public final class ChoreographedBooking {
    private final EventBus bus = new EventBus();
    private final Map<String, Long> captured = new ConcurrentHashMap<>();
    private final List<String> traceIdsSeenByInventory = new CopyOnWriteArrayList<>();
    private final List<String> events = new CopyOnWriteArrayList<>();

    public ChoreographedBooking() {
        bus.subscribe(OrderPlaced.class, event -> {
            events.add("OrderPlaced");
            captured.put(event.orderId(), event.amount());
            bus.publish(new PaymentTaken(event.orderId(), event.amount(), event.sku(), event.traceparent()));
        });
        bus.subscribe(PaymentTaken.class, event -> {
            events.add("PaymentTaken");
            traceIdsSeenByInventory.add(TraceContext.currentTraceId());
            if ("missing".equals(event.sku())) {
                bus.publish(new InventoryRejected(event.orderId(), event.traceparent()));
            } else {
                bus.publish(new InventoryReserved(event.orderId(), event.traceparent()));
            }
        });
        bus.subscribe(InventoryRejected.class, event -> {
            events.add("InventoryRejected");
            captured.remove(event.orderId());
            bus.publish(new RefundIssued(event.orderId(), event.traceparent()));
        });
        bus.subscribe(RefundIssued.class, event -> events.add("RefundIssued"));
        bus.subscribe(InventoryReserved.class, event -> events.add("InventoryReserved"));
    }

    public void place(String orderId, long amount, String sku) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        bus.publish(new OrderPlaced(orderId, amount, sku, TraceContext.traceparent()));
    }

    public boolean isCaptured(String orderId) {
        return captured.containsKey(orderId);
    }

    public List<String> events() {
        return List.copyOf(events);
    }

    public List<String> inventoryTraceIds() {
        return List.copyOf(traceIdsSeenByInventory);
    }

    public static final class EventBus {
        private final Map<Class<?>, List<Consumer<DomainEvent>>> handlers = new ConcurrentHashMap<>();

        public <T extends DomainEvent> void subscribe(Class<T> type, Consumer<T> handler) {
            handlers.computeIfAbsent(type, key -> new CopyOnWriteArrayList<>()).add(event -> handler.accept(type.cast(event)));
        }

        public void publish(DomainEvent event) {
            String header = event.traceparent() != null ? event.traceparent() : TraceContext.traceparent();
            DomainEvent traced = event.withTraceparent(header);
            String previous = TraceContext.traceparent();
            TraceContext.clear();
            try {
                for (Consumer<DomainEvent> handler : handlers.getOrDefault(traced.getClass(), List.of())) {
                    TraceContext.restore(traced.traceparent());
                    try {
                        handler.accept(traced);
                    } finally {
                        TraceContext.clear();
                    }
                }
            } finally {
                TraceContext.restore(previous);
            }
        }
    }
}
