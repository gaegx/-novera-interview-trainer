package dev.novera.trainer.kafkatrainer;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Упражнение 03 «Повтор и dead letter».
 * Сообщение с fail:true после коротких ретраев попадает в payments.DLT, обычное применяется один раз.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code kafkaListenerContainerFactory}.
 * Слушатели PaymentListener.onPayment и PaymentListener.onDead заглушки не содержат.
 * Тест: {@code ./mvnw -pl kafka test -Dtest=KafkaTrainerTest}.
 */
@Configuration
public class KafkaErrorConfig {
    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            KafkaTemplate<String, String> template) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(template,
                (ConsumerRecord<?, ?> record, Exception ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        factory.setCommonErrorHandler(new DefaultErrorHandler(recoverer, new FixedBackOff(20L, 2L)));
        return factory;
    }
}
