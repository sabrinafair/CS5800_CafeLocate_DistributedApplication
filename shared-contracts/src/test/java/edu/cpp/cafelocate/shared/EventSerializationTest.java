package edu.cpp.cafelocate.shared;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class EventSerializationTest {
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final GeoPoint point = new GeoPoint(34, -117);
    private final UUID id = UUID.fromString("c0a80101-0000-4000-8000-000000000001");
    private final Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");

    @Test void radiusEventRoundTripsWithoutAccountData() throws Exception {
        var request = new CafeSearchRequest.Builder().location(point).radiusMiles(5)
                .keywords(Set.of(Keyword.COFFEE)).build();
        var cafe = new Cafe("node-1", "Cafe One", point, null, null, null, Set.of(Keyword.COFFEE));
        var event = new CafesRetrievedEvent(id, createdAt, request, List.of(cafe));
        String json = mapper.writeValueAsString(event);
        var tree = mapper.readTree(json);
        assertEquals(4, tree.size());
        assertEquals(id.toString(), tree.get("searchId").asText());
        assertEquals(createdAt.toString(), tree.get("createdAt").asText());
        assertFalse(tree.has("account"));
        assertFalse(tree.has("password"));
        assertEquals(event, mapper.readValue(json, CafesRetrievedEvent.class));
    }
    @Test void emptyMapEventRoundTrips() throws Exception {
        var request = new CafeSearchRequest.Builder().location(point)
                .mapBounds(new MapBounds(35, 33, -116, -118)).build();
        var event = new CafesRetrievedEvent(id, createdAt, request, List.of());
        var actual = mapper.readValue(mapper.writeValueAsString(event), CafesRetrievedEvent.class);
        assertEquals(event, actual);
        assertNull(actual.request().radiusMiles());
        assertTrue(actual.cafes().isEmpty());
    }
    @Test void eventDefensivelyCopiesList() {
        var request = new CafeSearchRequest.Builder().location(point).build();
        var list = new ArrayList<Cafe>();
        var event = new CafesRetrievedEvent(id, createdAt, request, list);
        list.add(new Cafe("node-1", "Cafe", point, null, null, null, null));
        assertTrue(event.cafes().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> event.cafes().add(list.get(0)));
    }
}
