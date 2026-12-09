package edu.cpp.cafelocate.discovery.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.discovery.CafeDiscoveryApplication;
import edu.cpp.cafelocate.discovery.application.CafeDiscoveryFacade;
import edu.cpp.cafelocate.discovery.infrastructure.cache.SearchCache;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import static org.junit.jupiter.api.Assertions.*;

/** Real broker -> production consumer -> production facade -> cache, without REST yet. */
@SpringBootTest(classes=CafeDiscoveryApplication.class,webEnvironment=SpringBootTest.WebEnvironment.NONE,
        properties={"spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
                    "spring.kafka.producer.value-serializer=org.apache.kafka.common.serialization.StringSerializer"})
@EmbeddedKafka(partitions=1,topics="cafe.search.retrieved",kraft=true)
@DirtiesContext
class KafkaDiscoveryProcessingTest {
    @Autowired KafkaTemplate<String,String> template;
    @Autowired ObjectMapper mapper;
    @Autowired CafeDiscoveryFacade facade;
    @Autowired SearchCache cache;
    @Autowired EmbeddedKafkaBroker broker;

    @Test void actualFacadeProcessesAndAcknowledgesDuplicateAndEmptyResults() throws Exception {
        var origin=new GeoPoint(34,-117);
        var request=new CafeSearchRequest.Builder().location(origin).keywords(Set.of(Keyword.WIFI)).build();
        var cafe=new Cafe("node-1","Cafe",origin,null,null,null,Set.of(Keyword.WIFI));
        var excluded=new Cafe("node-2","Bakery",origin,null,null,null,Set.of(Keyword.BAKED_GOODS));
        var event=new CafesRetrievedEvent(UUID.randomUUID(),Instant.now(),request,List.of(cafe,excluded));
        var first=publish(event); awaitCommit(first);
        assertEquals(List.of(cafe),facade.getResults(event.searchId(),null).stream().map(r->r.cafe()).toList());
        var before=cache.get(event.searchId()).orElseThrow();
        var duplicate=publish(new CafesRetrievedEvent(event.searchId(),Instant.now(),request,List.of())); awaitCommit(duplicate);
        assertSame(before,cache.get(event.searchId()).orElseThrow());
        var empty=new CafesRetrievedEvent(UUID.randomUUID(),Instant.now(),request,List.of(excluded));
        awaitCommit(publish(empty)); assertEquals(List.of(),facade.getResults(empty.searchId(),null));
    }
    private org.apache.kafka.clients.producer.RecordMetadata publish(CafesRetrievedEvent event) throws Exception {
        return template.send("cafe.search.retrieved",event.searchId().toString(),mapper.writeValueAsString(event))
                .get(20,TimeUnit.SECONDS).getRecordMetadata();
    }
    private void awaitCommit(org.apache.kafka.clients.producer.RecordMetadata metadata) {
        org.awaitility.Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(()->{
            var offset=KafkaTestUtils.getCurrentOffset(broker.getBrokersAsString(),"cafe-discovery-service",metadata.topic(),metadata.partition());
            assertNotNull(offset); assertTrue(offset.offset() >= metadata.offset()+1);
        });
    }
}
