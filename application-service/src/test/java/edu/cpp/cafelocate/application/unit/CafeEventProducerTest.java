package edu.cpp.cafelocate.application.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import edu.cpp.cafelocate.application.domain.exception.BrokerUnavailableException;
import edu.cpp.cafelocate.application.infrastructure.event.CafeEventProducer;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CafeEventProducerTest {
    private static final String TOPIC = "cafe.search.retrieved";
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> template = mock(KafkaTemplate.class);
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final CafesRetrievedEvent event = new CafesRetrievedEvent(UUID.randomUUID(), Instant.now(),
            new CafeSearchRequest.Builder().location(new GeoPoint(34, -117)).build(), List.of());

    @Test void sendsSharedJsonWithSearchIdKey() throws Exception {
        when(template.send(eq(TOPIC), eq(event.searchId().toString()), anyString()))
                .thenReturn(CompletableFuture.completedFuture(null));
        new CafeEventProducer(template, mapper, TOPIC, "10s").publish(event);
        var payload = ArgumentCaptor.forClass(String.class);
        verify(template).send(eq(TOPIC), eq(event.searchId().toString()), payload.capture());
        assertEquals(event, mapper.readValue(payload.getValue(), CafesRetrievedEvent.class));
        assertEquals(4, mapper.readTree(payload.getValue()).size());
    }

    @Test void failedAcknowledgementBecomesBrokerUnavailable() {
        var failure = new IllegalStateException("broker error");
        when(template.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(failure));
        var error = assertThrows(BrokerUnavailableException.class,
                () -> new CafeEventProducer(template, mapper, TOPIC, "10s").publish(event));
        assertSame(failure, error.getCause());
    }

    @Test void synchronousSendFailureBecomesBrokerUnavailable() {
        when(template.send(anyString(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("metadata unavailable"));
        assertThrows(BrokerUnavailableException.class,
                () -> new CafeEventProducer(template, mapper, TOPIC, "10s").publish(event));
    }

    @Test void pendingAcknowledgementTimesOut() {
        CompletableFuture<SendResult<String, String>> pending = new CompletableFuture<>();
        when(template.send(anyString(), anyString(), anyString())).thenReturn(pending);
        var error = assertThrows(BrokerUnavailableException.class,
                () -> new CafeEventProducer(template, mapper, TOPIC, "100ms").publish(event));
        assertInstanceOf(TimeoutException.class, error.getCause());
    }

    @Test void interruptedWaitPreservesInterrupt() {
        when(template.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());
        try {
            Thread.currentThread().interrupt();
            var error = assertThrows(BrokerUnavailableException.class,
                    () -> new CafeEventProducer(template, mapper, TOPIC, "10s").publish(event));
            assertInstanceOf(InterruptedException.class, error.getCause());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }
}
