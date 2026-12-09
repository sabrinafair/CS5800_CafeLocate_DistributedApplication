package edu.cpp.cafelocate.application.infrastructure.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.exception.BrokerUnavailableException;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Publishes only the shared JSON contract, keyed by search UUID. */
@Component
public class CafeEventProducer {
    private final KafkaTemplate<String, String> template;
    private final ObjectMapper mapper;
    private final String topic;
    private final Duration timeout;

    public CafeEventProducer(KafkaTemplate<String, String> template, ObjectMapper mapper,
            @Value("${cafelocate.kafka.topic:cafe.search.retrieved}") String topic,
            @Value("${cafelocate.kafka.publication-timeout:10s}") String timeout) {
        this.template = template;
        this.mapper = mapper;
        this.topic = topic;
        this.timeout = DurationStyle.detectAndParse(timeout);
        if (topic.isBlank() || this.timeout.toMillis() < 1) {
            throw new IllegalArgumentException("Kafka topic and positive publication deadline required.");
        }
    }

    public void publish(CafesRetrievedEvent event) {
        long start = System.nanoTime();
        try {
            String json = mapper.writeValueAsString(event);
            // Kafka's max.block.ms also bounds blocking metadata/buffer acquisition in send().
            var pending = template.send(topic, event.searchId().toString(), json);
            long remaining = timeout.toNanos() - (System.nanoTime() - start);
            if (remaining <= 0) throw new TimeoutException("Publication deadline elapsed");
            pending.get(remaining, TimeUnit.NANOSECONDS);
            if (System.nanoTime() - start > timeout.toNanos()) {
                throw new TimeoutException("Publication acknowledgement arrived after deadline");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BrokerUnavailableException("Kafka publication interrupted.", e);
        } catch (TimeoutException e) {
            // A timeout is not proof that Kafka did not receive the event. Never return acceptance.
            throw new BrokerUnavailableException("Kafka publication timed out.", e);
        } catch (ExecutionException e) {
            throw new BrokerUnavailableException("Kafka publication failed.", e.getCause());
        } catch (JsonProcessingException | RuntimeException e) {
            throw new BrokerUnavailableException("Kafka publication failed.", e);
        }
    }
}
