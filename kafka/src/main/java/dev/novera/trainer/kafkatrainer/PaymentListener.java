package dev.novera.trainer.kafkatrainer;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class PaymentListener {
    private final PaymentApplier applier;
    public final List<String> good = new CopyOnWriteArrayList<>();
    public final List<String> dead = new CopyOnWriteArrayList<>();

    public PaymentListener(PaymentApplier applier) {
        this.applier = applier;
    }

    @KafkaListener(topics = "payments", groupId = "payments")
    public void onPayment(String payload) {
        if (payload.contains("\"fail\":true")) {
            throw new IllegalStateException("downstream");
        }
        String eventId = payload.split("\\|", 2)[0];
        long delta = Long.parseLong(payload.split("\\|", 2)[1]);
        applier.apply(eventId, delta);
        good.add(payload);
    }

    @KafkaListener(topics = "payments.DLT", groupId = "payments-dlt")
    public void onDead(String payload) {
        dead.add(payload);
    }
}
