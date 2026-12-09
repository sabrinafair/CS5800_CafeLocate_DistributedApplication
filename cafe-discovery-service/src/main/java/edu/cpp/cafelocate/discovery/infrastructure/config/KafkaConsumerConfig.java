package edu.cpp.cafelocate.discovery.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Retry failed processing without silently dropping a search or adding a new topic. */
@Configuration
public class KafkaConsumerConfig {
    @Bean
    DefaultErrorHandler kafkaErrorHandler(@Value("${cafelocate.kafka.retry-delay:1s}") String delay) {
        long millis = DurationStyle.detectAndParse(delay).toMillis();
        if (millis < 1) throw new IllegalArgumentException("Positive Kafka retry delay required.");
        // Persistent failures (including malformed messages) require operator correction;
        // a failing partition is blocked rather than acknowledging an unprocessed event.
        DefaultErrorHandler handler = new DefaultErrorHandler(new FixedBackOff(millis, FixedBackOff.UNLIMITED_ATTEMPTS));
        handler.setClassifications(java.util.Map.of(), true);
        return handler;
    }
}
