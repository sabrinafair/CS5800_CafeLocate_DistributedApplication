package edu.cpp.cafelocate.discovery.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.discovery.application.SearchEventProcessor;
import edu.cpp.cafelocate.discovery.infrastructure.config.KafkaConsumerConfig;
import edu.cpp.cafelocate.discovery.infrastructure.event.CafeEventConsumer;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = KafkaConsumptionTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"cafelocate.kafka.consumer.enabled=true", "cafelocate.kafka.retry-delay=100ms",
                "spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
                "spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer"})
@EmbeddedKafka(partitions = 1, topics = "cafe.search.retrieved", kraft = true)
@DirtiesContext
class KafkaConsumptionTest {
    @TestComponent
    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({KafkaAutoConfiguration.class, JacksonAutoConfiguration.class})
    @Import({KafkaConsumerConfig.class, CafeEventConsumer.class})
    static class Config {
        @Bean TestProcessor processor() { return new TestProcessor(); }
    }

    static class TestProcessor implements SearchEventProcessor {
        final AtomicInteger attempts = new AtomicInteger();
        final LinkedBlockingQueue<CafesRetrievedEvent> completed = new LinkedBlockingQueue<>();
        @Override public void processSearch(CafesRetrievedEvent event) {
            if (attempts.incrementAndGet() == 1) throw new IllegalStateException("simulated transient failure");
            completed.add(event);
        }
    }

    @Autowired EmbeddedKafkaBroker broker;
    @Autowired TestProcessor processor;
    @Autowired KafkaTemplate<String, String> template;
    @Autowired ObjectMapper mapper;

    @Test void brokerDeliversSharedEventAndRetriesFailedProcessing() throws Exception {
        var event = new CafesRetrievedEvent(UUID.randomUUID(), Instant.now(),
                new CafeSearchRequest.Builder().location(new GeoPoint(34, -117)).build(), List.of());
        var sent = template.send("cafe.search.retrieved", event.searchId().toString(), mapper.writeValueAsString(event))
                .get(20, TimeUnit.SECONDS);
        assertEquals(event, processor.completed.poll(30, TimeUnit.SECONDS));
        assertEquals(2, processor.attempts.get());
        var metadata = sent.getRecordMetadata();
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var committed = KafkaTestUtils.getCurrentOffset(broker.getBrokersAsString(),
                    "cafe-discovery-service", metadata.topic(), metadata.partition());
            assertNotNull(committed);
            assertEquals(metadata.offset() + 1, committed.offset());
        });
    }
}
