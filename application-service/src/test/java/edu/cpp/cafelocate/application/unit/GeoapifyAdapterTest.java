package edu.cpp.cafelocate.application.unit;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ArrayNode;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.infrastructure.adapter.*;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeoapifyAdapterTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final GeoapifyClient client = mock(GeoapifyClient.class);
    private final GeoapifyAdapter adapter = new GeoapifyAdapter(client);
    private final GeoPoint point = new GeoPoint(34.05,-117.75);
    private final String circle = "circle:-117.75,34.05,32187.0";
    private CafeSearchRequest radius() { return new CafeSearchRequest.Builder().location(point).keywords(Set.of(Keyword.WIFI,Keyword.OUTDOOR_SEATING)).build(); }
    private JsonNode fixture() throws Exception { try (var in = getClass().getResourceAsStream("/fixtures/geoapify-places.json")) { return mapper.readTree(in).path("features"); } }
    @Test void rawTagsMatchExistingRulesAndIds() throws Exception {
        when(client.deadline()).thenReturn(123L);
        when(client.places(circle,500,0,123L)).thenReturn(fixture());
        var cafes = adapter.retrieve(radius());
        assertEquals(List.of("node-1","way-2","relation-3","node-8"), cafes.stream().map(Cafe::id).toList());
        assertEquals(EnumSet.allOf(Keyword.class), cafes.get(0).keywords());
        assertEquals("123 Test Street", cafes.get(0).address());
        assertEquals("Mo-Fr 07:00-18:00", cafes.get(0).openingHours());
        assertEquals("+1 555 0100", cafes.get(0).phoneNumber());
        assertTrue(cafes.get(1).keywords().isEmpty()); // bakery and non-exact tags do not imply positives
        assertNull(cafes.get(1).openingHours());
        assertEquals(Set.of(Keyword.COFFEE,Keyword.TEA,Keyword.BAKED_GOODS), cafes.get(2).keywords());
        assertEquals(Set.of(Keyword.COFFEE,Keyword.BAKED_GOODS), cafes.get(3).keywords());
        assertEquals("Coffee Bakery", cafes.get(3).name());
        assertEquals("Mo-Fr 08:00-15:00", cafes.get(3).openingHours());
        verify(client).places(circle,500,0,123L); // selected AND filters still belong to Discovery
    }
    @Test void fullPageContinuesAndDeduplicatesAcrossOffsets() throws Exception {
        ArrayNode page = mapper.createArrayNode(); JsonNode sample=fixture().get(0); for(int i=0;i<500;i++) page.add(sample);
        when(client.deadline()).thenReturn(123L);
        when(client.places(circle,500,0,123L)).thenReturn(page);
        when(client.places(circle,500,500,123L)).thenReturn(fixture());
        assertEquals(4,adapter.retrieve(radius()).size());
        verify(client).places(circle,500,500,123L);
    }
    @Test void boundsAcrossAntimeridianSplitAndDeduplicate() throws Exception {
        when(client.deadline()).thenReturn(123L);
        when(client.places("rect:170.0,40.0,180.0,20.0",500,0,123L)).thenReturn(fixture());
        when(client.places("rect:-180.0,40.0,-170.0,20.0",500,0,123L)).thenReturn(fixture());
        var q=new CafeSearchRequest.Builder().location(new GeoPoint(30,180)).mapBounds(new MapBounds(40,20,-170,170)).build();
        assertEquals(4,adapter.retrieve(q).size());
    }
    @Test void normalRectangleAndEmptyPage() {
        when(client.places("rect:-118.0,35.0,-117.0,33.0",500,0,0L)).thenReturn(mapper.createArrayNode());
        assertTrue(adapter.retrieve(new CafeSearchRequest.Builder().location(point).mapBounds(new MapBounds(35,33,-117,-118)).build()).isEmpty());
    }
    @Test void failureOnLaterPageDoesNotReturnPartialResults() throws Exception {
        ArrayNode page=mapper.createArrayNode(); JsonNode sample=fixture().get(0); for(int i=0;i<500;i++) page.add(sample);
        when(client.places(circle,500,0,0L)).thenReturn(page);
        when(client.places(circle,500,500,0L)).thenThrow(new UpstreamUnavailableException("timeout"));
        var publisher = mock(org.springframework.context.ApplicationEventPublisher.class);
        var service = new edu.cpp.cafelocate.application.application.CafeRetrievalService(adapter, publisher);
        assertThrows(UpstreamUnavailableException.class,()->service.submitSearch(radius()));
        verifyNoInteractions(publisher);
    }
    @Test void fullPagesCannotLoopForever() throws Exception {
        ArrayNode page=mapper.createArrayNode(); JsonNode sample=fixture().get(0); for(int i=0;i<500;i++) page.add(sample);
        when(client.places(eq(circle),eq(500),anyInt(),eq(0L))).thenReturn(page);
        assertThrows(UpstreamUnavailableException.class,()->adapter.retrieve(radius()));
        verify(client,times(20)).places(eq(circle),eq(500),anyInt(),eq(0L));
    }
}
