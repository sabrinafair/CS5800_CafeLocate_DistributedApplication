package edu.cpp.cafelocate.discovery.infrastructure.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.discovery.application.SearchEventProcessor;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Kafka transport boundary; offsets are committed only after successful processing.
 * Stage 4 runtime delegates to CafeDiscoveryFacade; isolated transport tests may
 * supply a test processor instead.
 */
@Component
@ConditionalOnProperty(name = "cafelocate.kafka.consumer.enabled", havingValue = "true")
public class CafeEventConsumer {
    private final ObjectMapper mapper;
    private final SearchEventProcessor processor;

    public CafeEventConsumer(ObjectMapper mapper, SearchEventProcessor processor) {
        this.mapper = mapper;
        this.processor = processor;
    }

    @KafkaListener(topics = "${cafelocate.kafka.topic:cafe.search.retrieved}")
    public void receive(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (record.value() == null) throw new IllegalArgumentException("Missing event payload");
        CafesRetrievedEvent event = mapper.readValue(record.value(), CafesRetrievedEvent.class);
        if (event == null || !event.searchId().toString().equals(record.key())) {
            throw new IllegalArgumentException("Kafka key must match the event searchId");
        }
        consume(event);
    }

    public void consume(CafesRetrievedEvent event) {
        processor.processSearch(event); // Propagate failures so Kafka can redeliver.
    }
}
