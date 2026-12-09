package edu.cpp.cafelocate.application.infrastructure.config;

import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configures the blocking part of send() as well as the producer's future wait. */
@Configuration
public class KafkaProducerConfig {
    @Bean
    DefaultKafkaProducerFactoryCustomizer publicationDeadline(
            @Value("${cafelocate.kafka.publication-timeout:10s}") String timeout) {
        long millis = DurationStyle.detectAndParse(timeout).toMillis();
        if (millis < 1) throw new IllegalArgumentException("Positive Kafka publication timeout required.");
        return factory -> factory.updateConfigs(Map.of(ProducerConfig.MAX_BLOCK_MS_CONFIG, millis));
    }
}
