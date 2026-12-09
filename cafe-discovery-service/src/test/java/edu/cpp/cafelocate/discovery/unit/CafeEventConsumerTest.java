package edu.cpp.cafelocate.discovery.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import edu.cpp.cafelocate.discovery.application.SearchEventProcessor;
import edu.cpp.cafelocate.discovery.infrastructure.event.CafeEventConsumer;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CafeEventConsumerTest {
    private final SearchEventProcessor processor = mock(SearchEventProcessor.class);
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final CafeEventConsumer consumer = new CafeEventConsumer(mapper, processor);
    private final CafesRetrievedEvent event = new CafesRetrievedEvent(UUID.randomUUID(), Instant.now(),
            new CafeSearchRequest.Builder().location(new GeoPoint(34, -117)).build(), List.of());

    @Test void validJsonDelegatesToProcessor() throws Exception {
        consumer.receive(new ConsumerRecord<>("cafe.search.retrieved", 0, 0,
                event.searchId().toString(), mapper.writeValueAsString(event)));
        verify(processor).processSearch(event);
    }

    @Test void wrongKeyDoesNotProcess() throws Exception {
        var record = new ConsumerRecord<>("cafe.search.retrieved", 0, 0,
                UUID.randomUUID().toString(), mapper.writeValueAsString(event));
        assertThrows(IllegalArgumentException.class, () -> consumer.receive(record));
        verifyNoInteractions(processor);
    }

    @Test void malformedPayloadDoesNotProcess() {
        assertThrows(com.fasterxml.jackson.core.JsonProcessingException.class,
                () -> consumer.receive(new ConsumerRecord<>("cafe.search.retrieved", 0, 0, "key", "not json")));
        verifyNoInteractions(processor);
    }

    @Test void processingFailurePropagatesForRetry() {
        var failure = new IllegalStateException("processing failed");
        doThrow(failure).when(processor).processSearch(event);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> consumer.consume(event)));
    }
}
