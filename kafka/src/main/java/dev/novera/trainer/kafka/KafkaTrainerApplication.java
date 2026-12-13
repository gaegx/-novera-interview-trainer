package dev.novera.trainer.kafka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;

@SpringBootApplication(exclude = HibernateJpaAutoConfiguration.class)
public class KafkaTrainerApplication {

    public static void main(String[] args) {
        SpringApplication.run(KafkaTrainerApplication.class, args);
    }
}
