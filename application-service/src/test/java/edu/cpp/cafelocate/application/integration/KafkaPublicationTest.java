package edu.cpp.cafelocate.application.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.application.CafeRetrievalService;
import edu.cpp.cafelocate.application.application.event.CafesRetrievedListener;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.adapter.MockCafeAdapter;
import edu.cpp.cafelocate.application.infrastructure.adapter.MockCafeDataSource;
import edu.cpp.cafelocate.application.infrastructure.config.KafkaProducerConfig;
import edu.cpp.cafelocate.application.infrastructure.event.CafeEventProducer;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Duration;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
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
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = KafkaPublicationTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EmbeddedKafka(partitions = 1, topics = "cafe.search.retrieved", kraft = true)
@DirtiesContext
class KafkaPublicationTest {
    @TestComponent
    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({KafkaAutoConfiguration.class, JacksonAutoConfiguration.class})
    @Import({KafkaProducerConfig.class, CafeEventProducer.class, CafeRetrievalService.class, CafesRetrievedListener.class})
    static class Config {
        @Bean CafeProvider provider() { return new MockCafeAdapter(new MockCafeDataSource()); }
    }

    @Autowired EmbeddedKafkaBroker broker;
    @Autowired CafeRetrievalService service;
    @Autowired ObjectMapper mapper;

    @Test void acknowledgedSearchPublishesActualKafkaRecord() throws Exception {
        var props = KafkaTestUtils.consumerProps("publication-test-" + UUID.randomUUID(), "false", broker);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (var consumer = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer())) {
            broker.consumeFromAnEmbeddedTopic(consumer, "cafe.search.retrieved");
            var request = new CafeSearchRequest.Builder().location(new GeoPoint(34.05, -117.75)).build();
            var id = service.submitSearch(request);
            var record = KafkaTestUtils.getSingleRecord(consumer, "cafe.search.retrieved", Duration.ofSeconds(20));
            var event = mapper.readValue(record.value(), CafesRetrievedEvent.class);
            assertEquals(id.toString(), record.key());
            assertEquals(id, event.searchId());
            assertEquals(request, event.request());
            assertEquals(7, event.cafes().size());
            assertEquals(4, mapper.readTree(record.value()).size());
        }
    }
}
