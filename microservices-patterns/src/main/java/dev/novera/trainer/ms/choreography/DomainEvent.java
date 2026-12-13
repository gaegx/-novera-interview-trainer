package dev.novera.trainer.ms.choreography;

public sealed interface DomainEvent permits OrderPlaced, PaymentTaken, InventoryReserved, InventoryRejected, RefundIssued {
    String traceparent();

    DomainEvent withTraceparent(String traceparent);
}

record OrderPlaced(String orderId, long amount, String sku, String traceparent) implements DomainEvent {
    @Override
    public OrderPlaced withTraceparent(String traceparent) {
        return new OrderPlaced(orderId, amount, sku, traceparent);
    }
}

record PaymentTaken(String orderId, long amount, String sku, String traceparent) implements DomainEvent {
    @Override
    public PaymentTaken withTraceparent(String traceparent) {
        return new PaymentTaken(orderId, amount, sku, traceparent);
    }
}

record InventoryReserved(String orderId, String traceparent) implements DomainEvent {
    @Override
    public InventoryReserved withTraceparent(String traceparent) {
        return new InventoryReserved(orderId, traceparent);
    }
}

record InventoryRejected(String orderId, String traceparent) implements DomainEvent {
    @Override
    public InventoryRejected withTraceparent(String traceparent) {
        return new InventoryRejected(orderId, traceparent);
    }
}

record RefundIssued(String orderId, String traceparent) implements DomainEvent {
    @Override
    public RefundIssued withTraceparent(String traceparent) {
        return new RefundIssued(orderId, traceparent);
    }
}
