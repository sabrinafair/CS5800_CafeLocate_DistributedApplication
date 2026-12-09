package edu.cpp.cafelocate.application.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.infrastructure.adapter.*;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OverpassAdapterTest {
    private OverpassClient client;
    private OverpassAdapter adapter;
    private final GeoPoint location = new GeoPoint(34.05, -117.75);
    @BeforeEach void setup() {
        client = mock(OverpassClient.class);
        when(client.timeoutSeconds()).thenReturn(10L);
        adapter = new OverpassAdapter(client, new ObjectMapper());
    }
    private CafeSearchRequest radiusRequest() {
        return new CafeSearchRequest.Builder().location(location).radiusMiles(5).keywords(Set.of(Keyword.WIFI)).build();
    }
    @Test void radiusQueryIncludesBothEstablishmentTypesButNotKeywordFilters() {
        when(client.executeQuery(anyString())).thenReturn("{\"elements\":[]}");
        assertTrue(adapter.retrieve(radiusRequest()).isEmpty());
        var query = ArgumentCaptor.forClass(String.class);
        verify(client).executeQuery(query.capture());
        String text = query.getValue();
        assertTrue(text.contains("[out:json][timeout:10]"));
        assertTrue(text.contains("nwr[\"amenity\"=\"cafe\"][\"name\"](around:8046.72,34.05,-117.75)"));
        assertTrue(text.contains("nwr[\"shop\"=\"bakery\"][\"name\"](around:8046.72,34.05,-117.75)"));
        assertTrue(text.endsWith("out center;"));
        assertFalse(text.contains("internet_access"));
    }
    @Test void mapQueryUsesSouthWestNorthEastWithoutRadius() {
        when(client.executeQuery(anyString())).thenReturn("{\"elements\":[]}");
        adapter.retrieve(new CafeSearchRequest.Builder().location(location)
                .mapBounds(new MapBounds(35,34,-117,-118)).build());
        var query = ArgumentCaptor.forClass(String.class);
        verify(client).executeQuery(query.capture());
        assertTrue(query.getValue().contains("(34.0,-118.0,35.0,-117.0)"));
        assertFalse(query.getValue().contains("around:"));
    }
    @Test void antimeridianQueryUsesTwoValidBoxes() {
        when(client.executeQuery(anyString())).thenReturn("{\"elements\":[]}");
        adapter.retrieve(new CafeSearchRequest.Builder().location(new GeoPoint(0,180))
                .mapBounds(new MapBounds(1,-1,-179,179)).build());
        var query = ArgumentCaptor.forClass(String.class);
        verify(client).executeQuery(query.capture());
        assertTrue(query.getValue().contains("(-1.0,179.0,1.0,180.0)"));
        assertTrue(query.getValue().contains("(-1.0,-180.0,1.0,-179.0)"));
    }
    @Test void mapsNodesWaysRelationsAndAllApprovedKeywordsWithoutFinalFiltering() throws Exception {
        try (var in = getClass().getResourceAsStream("/fixtures/overpass-response.json")) {
            assertNotNull(in);
            when(client.executeQuery(anyString())).thenReturn(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        List<Cafe> cafes = adapter.retrieve(radiusRequest());
        assertEquals(List.of("node-123","way-123","relation-123","node-124"), cafes.stream().map(Cafe::id).toList());
        Cafe first = cafes.get(0);
        assertEquals("All Tags Cafe", first.name());
        assertEquals(EnumSet.allOf(Keyword.class), first.keywords());
        assertEquals("10 Main St, Pomona CA 91768", first.address());
        assertEquals("Mo-Fr 08:00-17:00", first.openingHours());
        assertEquals("555-0100", first.phoneNumber());
        assertEquals(new GeoPoint(34.06,-117.75), cafes.get(1).location());
        assertEquals(Set.of(Keyword.COFFEE,Keyword.BAKED_GOODS), cafes.get(1).keywords());
        assertEquals(Set.of(Keyword.COFFEE,Keyword.BAKED_GOODS), cafes.get(2).keywords());
        assertTrue(cafes.get(3).keywords().isEmpty());
        assertNull(cafes.get(3).openingHours());
        assertNull(cafes.get(3).address());
    }
    @ParameterizedTest @ValueSource(strings={"not json", "{}", "null", "{\"elements\":[],\"remark\":\"runtime error: timeout\"}"})
    void invalidOrIncompleteResponseIsNotAnEmptySuccess(String json) {
        when(client.executeQuery(anyString())).thenReturn(json);
        assertThrows(UpstreamUnavailableException.class, () -> adapter.retrieve(radiusRequest()));
    }
    @Test void upstreamFailurePropagatesWithoutFallback() {
        when(client.executeQuery(anyString())).thenThrow(new UpstreamUnavailableException("timeout"));
        assertThrows(UpstreamUnavailableException.class, () -> adapter.retrieve(radiusRequest()));
        verify(client,times(1)).executeQuery(anyString());
    }
}
